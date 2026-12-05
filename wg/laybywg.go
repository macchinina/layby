// Package laybywg runs WireGuard entirely inside Layby (no system VPN) and exposes it as a SOCKS5 proxy on
// 127.0.0.1 for Layby's own traffic. It also signs in to Private Internet Access with the user's normal login and
// builds a WireGuard config, following PIA's official manual-connections scripts (MIT).
// Built for Android with gomobile; the Kotlin side is app/src/main/java/app/layby/Vpn.kt.
package laybywg

import (
	"bytes"
	"context"
	"crypto/rand"
	"crypto/tls"
	"crypto/x509"
	_ "embed"
	"encoding/base64"
	"encoding/json"
	"errors"
	"fmt"
	"io"
	"mime/multipart"
	"net"
	"net/http"
	"net/url"
	"os"
	"sort"
	"strings"
	"sync"
	"time"

	socks5 "github.com/things-go/go-socks5"
	"github.com/windtf/wireproxy"
	"golang.org/x/crypto/curve25519"
	"golang.zx2c4.com/wireguard/device"
)

type instance struct {
	ln net.Listener
	vt *wireproxy.VirtualTun
}

var (
	mu        sync.Mutex
	instances = map[int]*instance{}
)

// Start brings up the WireGuard config in the file at path and returns the port of a local SOCKS5 proxy
// (no login, 127.0.0.1 only) whose connections all go through the tunnel, DNS included.
func Start(path string) (int, error) {
	conf, err := wireproxy.ParseConfig(path)
	if err != nil {
		return 0, fmt.Errorf("the WireGuard file isn't valid: %v", err)
	}
	vt, err := wireproxy.StartWireguard(conf, device.LogLevelError)
	if err != nil {
		return 0, fmt.Errorf("couldn't start WireGuard: %v", err)
	}
	ln, err := net.Listen("tcp", "127.0.0.1:0")
	if err != nil {
		vt.Dev.Close()
		return 0, err
	}
	srv := socks5.NewServer(socks5.WithDial(vt.Tnet.DialContext), socks5.WithResolver(vt))
	go srv.Serve(ln)
	port := ln.Addr().(*net.TCPAddr).Port
	mu.Lock()
	instances[port] = &instance{ln, vt}
	mu.Unlock()
	return port, nil
}

// Stop shuts down the tunnel started on port.
func Stop(port int) {
	mu.Lock()
	in := instances[port]
	delete(instances, port)
	mu.Unlock()
	if in != nil {
		in.ln.Close()
		in.vt.Dev.Close()
	}
}

// ---- Private Internet Access ----

//go:embed pia-ca.crt
var piaCA []byte

var direct = &http.Client{Timeout: 20 * time.Second, Transport: &http.Transport{Proxy: nil}}

type piaServer struct {
	IP string `json:"ip"`
	CN string `json:"cn"`
}
type piaRegion struct {
	ID      string `json:"id"`
	Name    string `json:"name"`
	Country string `json:"country"`
	Offline bool   `json:"offline"`
	Servers struct {
		WG []piaServer `json:"wg"`
	} `json:"servers"`
}

func piaRegionsRaw() ([]piaRegion, error) {
	resp, err := direct.Get("https://serverlist.piaservers.net/vpninfo/servers/v6")
	if err != nil {
		return nil, fmt.Errorf("couldn't reach PIA's server list: %v", err)
	}
	defer resp.Body.Close()
	body, _ := io.ReadAll(resp.Body)
	// The list is one JSON line followed by a signature.
	if i := bytes.IndexByte(body, '\n'); i > 0 {
		body = body[:i]
	}
	var list struct {
		Regions []piaRegion `json:"regions"`
	}
	if err := json.Unmarshal(body, &list); err != nil {
		return nil, fmt.Errorf("PIA's server list couldn't be read")
	}
	var out []piaRegion
	for _, r := range list.Regions {
		if !r.Offline && len(r.Servers.WG) > 0 {
			out = append(out, r)
		}
	}
	sort.Slice(out, func(i, j int) bool { return out[i].Name < out[j].Name })
	return out, nil
}

// PiaRegions returns the WireGuard regions as a JSON array of {"id","name","country"}.
func PiaRegions() (string, error) {
	rs, err := piaRegionsRaw()
	if err != nil {
		return "", err
	}
	type item struct {
		ID      string `json:"id"`
		Name    string `json:"name"`
		Country string `json:"country"`
	}
	var items []item
	for _, r := range rs {
		items = append(items, item{r.ID, r.Name, r.Country})
	}
	b, _ := json.Marshal(items)
	return string(b), nil
}

func piaToken(user, pass string) (string, error) {
	var buf bytes.Buffer
	w := multipart.NewWriter(&buf)
	w.WriteField("username", user)
	w.WriteField("password", pass)
	w.Close()
	req, _ := http.NewRequest("POST", "https://www.privateinternetaccess.com/api/client/v2/token", &buf)
	req.Header.Set("Content-Type", w.FormDataContentType())
	resp, err := direct.Do(req)
	if err != nil {
		return "", fmt.Errorf("couldn't reach PIA to sign in: %v", err)
	}
	defer resp.Body.Close()
	var t struct {
		Token string `json:"token"`
	}
	json.NewDecoder(resp.Body).Decode(&t)
	if t.Token == "" {
		return "", errors.New("PIA didn't accept the username or password (use your normal PIA login, the one starting with p)")
	}
	return t.Token, nil
}

func keyPair() (priv, pub string, err error) {
	var k [32]byte
	if _, err = rand.Read(k[:]); err != nil {
		return
	}
	k[0] &= 248
	k[31] = (k[31] & 127) | 64
	p, err := curve25519.X25519(k[:], curve25519.Basepoint)
	if err != nil {
		return
	}
	return base64.StdEncoding.EncodeToString(k[:]), base64.StdEncoding.EncodeToString(p), nil
}

// PiaConfig signs in to PIA with the normal login, registers a fresh WireGuard key on a server of the region
// and returns a ready WireGuard config (wg-quick format).
func PiaConfig(user, pass, regionID string) (string, error) {
	rs, err := piaRegionsRaw()
	if err != nil {
		return "", err
	}
	var region *piaRegion
	for i := range rs {
		if rs[i].ID == regionID {
			region = &rs[i]
		}
	}
	if region == nil {
		return "", errors.New("that PIA location isn't available right now: pick another one")
	}
	token, err := piaToken(user, pass)
	if err != nil {
		return "", err
	}
	priv, pub, err := keyPair()
	if err != nil {
		return "", err
	}
	srv := region.Servers.WG[0]
	pool := x509.NewCertPool()
	pool.AppendCertsFromPEM(piaCA)
	client := &http.Client{Timeout: 20 * time.Second, Transport: &http.Transport{
		Proxy:           nil,
		TLSClientConfig: &tls.Config{RootCAs: pool, ServerName: srv.CN},
		DialContext: func(ctx context.Context, network, _ string) (net.Conn, error) {
			return (&net.Dialer{}).DialContext(ctx, network, net.JoinHostPort(srv.IP, "1337"))
		},
	}}
	q := url.Values{"pt": {token}, "pubkey": {pub}}
	resp, err := client.Get("https://" + srv.CN + ":1337/addKey?" + q.Encode())
	if err != nil {
		return "", fmt.Errorf("couldn't register with the PIA server: %v", err)
	}
	defer resp.Body.Close()
	var r struct {
		Status     string   `json:"status"`
		ServerKey  string   `json:"server_key"`
		ServerPort int      `json:"server_port"`
		ServerIP   string   `json:"server_ip"`
		PeerIP     string   `json:"peer_ip"`
		DNSServers []string `json:"dns_servers"`
	}
	if err := json.NewDecoder(resp.Body).Decode(&r); err != nil || r.Status != "OK" {
		return "", fmt.Errorf("the PIA server refused the connection (%s)", r.Status)
	}
	dns := ""
	if len(r.DNSServers) > 0 {
		dns = "DNS = " + r.DNSServers[0] + "\n"
	}
	return fmt.Sprintf("[Interface]\nAddress = %s\nPrivateKey = %s\n%s\n[Peer]\nPublicKey = %s\nAllowedIPs = 0.0.0.0/0\nEndpoint = %s:%d\nPersistentKeepalive = 25\n",
		r.PeerIP, priv, dns, r.ServerKey, r.ServerIP, r.ServerPort), nil
}

// Describe returns a short "Endpoint host" summary of a WireGuard file, or an error if it isn't one.
func Describe(conf string) (string, error) {
	if !strings.Contains(conf, "[Interface]") || !strings.Contains(conf, "[Peer]") {
		return "", errors.New("that isn't a WireGuard file (it needs [Interface] and [Peer])")
	}
	for _, l := range strings.Split(conf, "\n") {
		k, v, ok := strings.Cut(l, "=")
		if ok && strings.EqualFold(strings.TrimSpace(k), "Endpoint") {
			return strings.TrimSpace(v), nil
		}
	}
	return "", errors.New("the WireGuard file has no Endpoint")
}

var _ = os.Getenv
