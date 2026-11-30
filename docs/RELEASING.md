# Releasing

## One-time: create the signing key
Releases must always be signed with the **same** key, or users can't update. Create it once and keep it
safe (password manager + an offline copy). **Never commit it.**

```bash
keytool -genkeypair -v -keystore layby.jks -alias layby -keyalg RSA -keysize 4096 -validity 36500
base64 -i layby.jks | pbcopy      # macOS: copies the key as text
```

In the GitHub repository → *Settings → Secrets and variables → Actions*, add:

| Secret | Value |
|---|---|
| `LAYBY_KEYSTORE_B64` | the base64 text copied above |
| `LAYBY_KEYSTORE_PASSWORD` | the keystore password |
| `LAYBY_KEY_ALIAS` | `layby` |
| `LAYBY_KEY_PASSWORD` | the key password |

## Each release
1. Bump `versionCode` (+1) and `versionName` in `app/build.gradle.kts`.
2. Commit, then tag and push: `git tag v1.0.1 && git push origin v1.0.1`.
3. GitHub Actions builds the signed APK and publishes it on the Releases page.
