# Installer Layby

**Autres langues :** [English](INSTALL.md) · [Italiano](INSTALL.it.md) · [Español](INSTALL.es.md) · [Deutsch](INSTALL.de.md) · [Polski](INSTALL.pl.md) · [Türkçe](INSTALL.tr.md) · [العربية](INSTALL.ar.md)

> 🚘 **Votre voiture n'a pas Android Auto** (Tesla, Volvo, Polestar…) ? Rien à installer : ouvrez **[getlayby.com/car](https://getlayby.com/car)** dans le navigateur de la voiture.

Ce guide vous accompagne pas à pas : de la préparation du téléphone jusqu'à l'affichage de Layby sur l'écran de la voiture. Comptez environ 10 minutes.

> **À l'arrêt uniquement.** Layby masque les vidéos et les pages web dès que la voiture roule (le son continue). Cela ne peut pas être désactivé : c'est voulu.

---

## Ce qu'il vous faut

- Un téléphone **Android 8.0 ou plus récent** avec **Android Auto** (filaire ou sans fil).
- Une connexion internet pour télécharger le fichier (environ 25 Mo).
- Une appli « installateur » pour qu'Android Auto accepte Layby (voir étape 2). Les plus utilisées sont **AA Enabler**, **UnknownAuto** et **KingInstaller**.

### Pourquoi un installateur spécial ?

Android Auto n'affiche que les applis qui semblent installées depuis le Play Store. Layby n'est pas sur le Play Store (Google n'accepte pas pour l'instant les applis vidéo et web pour Android Auto sur téléphone). Si vous installez le fichier en le touchant simplement, Layby fonctionne sur le téléphone mais **n'apparaît pas dans la voiture**. Les installateurs ci-dessus l'installent de façon à ce qu'Android Auto l'accepte.

> **La correction de Layby (expérimentale).** Vous avez déjà installé Layby en touchant le fichier ? Ouvrez-la : si un avertissement jaune indique **Android Auto masque Layby**, touchez **Corriger**. Layby se réinstalle elle-même comme Android Auto l'attend, en gardant vos réglages. C'est une méthode nouvelle et alternative, pas la plus courante : elle marche sur beaucoup de téléphones mais pas tous (certains Xiaomi, Honor et realme l'ignorent). Si Layby indique ensuite que ça n'a pas marché, utilisez un installateur ci-dessous. Vos réglages sont conservés dans tous les cas.

---

## Étape 1 · Autorisez le téléphone à installer des applis téléchargées

Par sécurité, Android bloque les applis qui ne viennent pas du Play Store. Il suffit d'autoriser l'appli avec laquelle vous ouvrez le fichier (en général l'installateur de l'étape 2, ou Chrome, ou Fichiers).

**Sur la plupart des téléphones :**
1. Ouvrez **Paramètres**.
2. Allez dans **Applications** › **Accès spécial des applications** (sur certains téléphones, dans le menu **⋮** en haut à droite).
3. Touchez **Installer des applis inconnues**.
4. Choisissez l'appli avec laquelle vous allez installer (par exemple *UnknownAuto*, *Chrome* ou *Fichiers*) et activez **Autoriser cette source**.

**Sur Samsung :** Paramètres › **Applications** › **⋮** › **Accès spécial** › **Installation d'applications inconnues**.

> Pas d'inquiétude si vous ne le trouvez pas tout de suite : au moment d'installer, Android affiche lui-même un avertissement avec un bouton **Paramètres** qui mène au bon endroit.

---

## Étape 2 · Installez l'appli installateur

Choisissez-en **une** :

| Installateur | Prix | Remarques |
|---|---|---|
| **AAAI** | gratuit | recommandé : open source, Layby est dans son catalogue et il signale les mises à jour |
| **AA Enabler** | payant | très utilisé, simple |
| **UnknownAuto** | gratuit | fonctionne sur la plupart des téléphones |
| **KingInstaller** | gratuit | essayez-le si les autres ne marchent pas (son mode Shizuku fonctionne sur plus de téléphones) |

> **Avec AAAI, vous pouvez sauter l'étape 3 :** ouvrez AAAI, trouvez **Layby** dans la liste (filtre **AA**) et touchez **Installer**. Quand une nouvelle version de Layby sort, AAAI vous prévient et la met à jour sans rien perdre. Téléchargez-le depuis sa [page des versions](https://github.com/pablosguajardo/AAAI/releases/latest).

Cherchez-le sur le Play Store ou sur le site de son développeur et installez-le comme n'importe quelle appli.

---

## Étape 3 · Téléchargez Layby

Sur le téléphone, ouvrez ce lien : **[Télécharger la dernière version de Layby](https://github.com/macchinina/layby/releases/latest/download/Layby.apk)**

Ou allez sur la page [Releases](https://github.com/macchinina/layby/releases/latest) et touchez **Layby.apk**.

- Attendez que le téléchargement soit **terminé** (environ 25 Mo) avant de l'ouvrir.
- Si Chrome avertit que le fichier « peut être dangereux », touchez **Télécharger quand même** : c'est l'avertissement habituel pour tout fichier APK.

---

## Étape 4 · Installez Layby avec l'installateur

1. Ouvrez l'installateur choisi (AA Enabler, UnknownAuto ou KingInstaller).
2. Choisissez **Layby.apk** dans le dossier **Téléchargements**.
3. Confirmez l'installation.

Si **Google Play Protect** indique « Appli non sécurisée » ou « Appli inconnue », touchez **Plus de détails** › **Installer quand même**. Cela arrive avec toutes les applis qui ne viennent pas du Play Store. Layby est open source : tout son code est ici sur GitHub.

---

## Étape 5 · Activez les « Sources inconnues » dans Android Auto

1. Ouvrez les paramètres d'**Android Auto** :
   - sur beaucoup de téléphones : Paramètres › **Appareils connectés** › **Préférences de connexion** › **Android Auto** ;
   - sur Samsung : Paramètres › **Appareils connectés** › **Android Auto** ;
   - ou cherchez « Android Auto » dans les Paramètres.
2. Descendez tout en bas et touchez **Version** **10 fois** de suite. Touchez **OK** quand on vous propose d'activer les paramètres développeur.
3. Touchez **⋮** en haut à droite › **Paramètres développeur**.
4. Activez **Sources inconnues**.

---

## Étape 6 · Faites apparaître Layby dans la voiture

1. Toujours dans les paramètres d'Android Auto, touchez **Personnaliser le lanceur d'applications**.
2. Cochez **Layby** et, si vous voulez, remontez-la en haut.
3. Connectez le téléphone à la voiture (ou reconnectez-le s'il l'était déjà).

---

## Étape 7 · Première configuration sur le téléphone

Ouvrez **Layby sur le téléphone**. Elle est en français si le téléphone est en français (à partir de la version 3.1) ; vous pouvez changer de langue dans **Aide et réglages** › **Langue**. Depuis Layby 3.2.1, les réglages techniques (VPN, synchro du son, blocage des pubs, Commandes simples), la vérification de la configuration et les questions et réponses sont dans **Aide et réglages** › **Réglages avancés et aide** ; dans les versions précédentes, directement dans **Aide et réglages**.

1. **Services de streaming :** la première fois, Layby affiche les services de votre pays. Touchez **Ajouter** à côté de ceux que vous utilisez (plus tard : **Modifier les services de streaming**).
2. **Connectez-vous une seule fois** à chaque service sur le téléphone : la voiture utilise les mêmes connexions.
3. Facultatif :
   - **Musique dans la voiture :** dans **Aide et réglages**, activez **Musique dans la voiture** et accordez l'« accès aux notifications ».
   - **Vidéos du téléphone sur la voiture :** touchez **Autoriser** pour regarder en voiture les vidéos enregistrées sur le téléphone.
   - **Mes équipes :** choisissez des équipes ou des compétitions (football, F1, NBA…) pour voir leurs prochains matchs en voiture.
   - **Son et image synchronisés :** si, en voiture, le son arrive avant l'image, réglez un petit retard dans **Aide et réglages** › **Réglages avancés et aide**.

C'est fait ! En voiture, à l'arrêt, ouvrez **Layby** depuis le menu des applis d'Android Auto.

---

## Mises à jour automatiques avec Obtainium (facultatif)

[Obtainium](https://github.com/ImranR98/Obtainium) installe Layby directement depuis GitHub et le met à jour tout seul. Android Auto n'affiche Layby que s'il semble installé par Google Play : Obtainium doit donc installer via **Shizuku**, avec son option pour **installer en tant que Google Play** activée (Obtainium › Paramètres). Sans elle, Android Auto masque Layby.

1. Installez Obtainium et [Shizuku](https://shizuku.rikka.app), puis démarrez Shizuku.
2. Dans Obtainium › Paramètres, choisissez Shizuku comme méthode d'installation et activez l'installation en tant que Google Play.
3. Sur le téléphone, ouvrez [ce lien](obtainium://app/%7B%22id%22%3A%22app.layby%22%2C%22url%22%3A%22https%3A%2F%2Fgithub.com%2Fmacchinina%2Flayby%22%2C%22author%22%3A%22macchinina%22%2C%22name%22%3A%22Layby%22%2C%22additionalSettings%22%3A%22%7B%5C%22apkFilterRegEx%5C%22%3A%5C%22%5ELayby%5C%5C%5C%5C.apk%24%5C%22%2C%5C%22includePrereleases%5C%22%3Afalse%7D%22%7D) (ou ajoutez `https://github.com/macchinina/layby` dans Obtainium), puis installez.

Quand Obtainium a installé Layby, Layby lui laisse les avis de mise à jour.
## Réparer avec Shizuku (à partir de 4.1.0-beta6)

Sur les téléphones Pixel, Xiaomi, Motorola, OPPO, OnePlus, Nothing, Nubia, realme et Oukitel, Android ignore souvent **Corriger** : Layby propose donc d'abord **Réparer avec Shizuku**. Installez l'app gratuite [Shizuku](https://play.google.com/store/apps/details?id=moe.shizuku.privileged.api) et démarrez-la avec le **Débogage sans fil** (Shizuku montre les étapes ; les options pour les développeurs s'activent dans Paramètres › À propos du téléphone › touchez 7 fois **Numéro de build**). Touchez ensuite **Réparer avec Shizuku** dans Layby et autorisez Layby dans Shizuku : Layby se réinstalle comme l'attend Android Auto et vos réglages sont conservés. Sur Xiaomi, activez aussi les réglages de la section suivante.

## Téléphones Xiaomi, Redmi et POCO

Xiaomi cache quelques réglages dont les installateurs ont besoin. Essayez d'abord **Corriger maintenant** dans Layby (cela marche sur la plupart des Xiaomi) ; si Layby n'apparaît toujours pas dans la voiture, utilisez l'une de ces méthodes.

**Avec un installateur qui utilise Shizuku (UnknownAuto, KingInstaller, Obtainium)**

1. Activez les options pour les développeurs : Paramètres › À propos du téléphone › touchez 7 fois **Version de l'OS** (ou **Version MIUI**).
2. Dans Paramètres › Paramètres supplémentaires › **Options pour les développeurs**, activez **Débogage USB**, **Débogage sans fil** et **Débogage USB (paramètres de sécurité)**. Ce dernier est l'étape propre à Xiaomi : sans lui, Shizuku ne peut pas installer. Xiaomi demande de se connecter avec un **compte Xiaomi** et parfois une carte SIM dans le téléphone.
3. Sur les anciennes versions de MIUI, si **Activer l'optimisation MIUI** apparaît en bas des options pour les développeurs, désactivez-la.
4. Suivez ensuite l'étape 4 avec l'installateur, en choisissant d'installer comme Google Play.

**Depuis un ordinateur (ADB), sans appli installateur**

1. Sur le téléphone, dans **Options pour les développeurs**, activez **Débogage USB**, **Installer via USB** et **Débogage USB (paramètres de sécurité)** (sans les deux derniers, Xiaomi refuse avec `INSTALL_FAILED_USER_RESTRICTED`).
2. Sur l'ordinateur, téléchargez les [Android SDK Platform-Tools](https://developer.android.com/tools/releases/platform-tools) de Google et décompressez-les, puis téléchargez **Layby.apk** (étape 3).
3. Branchez le téléphone avec le câble USB et touchez **Autoriser** sur « Autoriser le débogage USB ? ». Dans un terminal ouvert dans le dossier platform-tools, `./adb devices` doit afficher le téléphone comme `device` (sous Windows, tapez `adb` au lieu de `./adb`).
4. Installez Layby comme s'il venait de Google Play (avec le chemin où vous avez enregistré l'APK) et confirmez sur le téléphone si Xiaomi le demande :

   ```
   ./adb install -r -i com.android.vending ~/Downloads/Layby.apk
   ```

5. La réponse doit être `Success`. Redémarrez Android Auto (ou reconnectez la voiture) et Layby est là. Si la commande est refusée, copiez l'APK sur le téléphone et installez-le depuis celui-ci :

   ```
   ./adb push ~/Downloads/Layby.apk /data/local/tmp/Layby.apk
   ./adb shell pm install -r -i com.android.vending /data/local/tmp/Layby.apk
   ```

Si Layby disparaît d'Android Auto après une mise à jour, relancez la commande d'installation. Vous pouvez ensuite désactiver le débogage USB.

**Ensuite :** Xiaomi ferme les applis en arrière-plan de façon agressive. Dans Paramètres › Applis › Layby, activez **Démarrage automatique** et réglez **Économiseur de batterie** sur **Aucune restriction**, pour que Layby ne se ferme pas en voiture et que les enregistrements TV programmés démarrent.

## Téléphones rootés : LSPosed ou Vector (depuis la 4.1.0-beta1)

Si votre téléphone est rooté avec LSPosed ou Vector, vous pouvez vous passer de l'appli installateur :

1. Installez Layby comme n'importe quelle appli (depuis l'APK).
2. Dans LSPosed (ou Vector) › Modules, activez **Layby** et cochez **Android Auto** dans sa portée.
3. Forcez l'arrêt d'Android Auto (Paramètres › Applications › Android Auto › Forcer l'arrêt), puis branchez la voiture.

Android Auto affiche alors Layby quelle que soit la façon dont il a été installé, et les mises à jour s'installent comme pour toute appli. Seulement dans Android Auto, et seulement pour Layby, la réponse à « qui l'a installé » devient Google Play. La *Vérification de la configuration* de Layby indique quand le module est actif.

## Mises à jour

- Layby vous prévient quand une nouvelle version sort.
- Dans Layby, vous pouvez aussi toucher **Installer** dans la bannière de mise à jour : la mise à jour s'installe comme avec **Corriger**, et Android Auto continue d'afficher Layby (sur les téléphones où la correction marche).
- Installez la mise à jour **avec le même installateur** (AA Enabler, UnknownAuto ou KingInstaller), par-dessus la version que vous avez déjà.
- **Ne désinstallez pas avant**, sinon vous perdez vos connexions et vos réglages. Toutes les versions sont signées avec la même clé, elles s'installent donc l'une sur l'autre.
- N'utilisez pas d'applis comme Obtainium pour mettre à jour : Android Auto masquerait alors Layby.
- Ouvrez le fichier téléchargé **avec l'installateur**. Ne le touchez pas depuis la notification, Chrome ou Fichiers : Android Auto masquerait Layby. Si cela arrive, Layby vous le dit sur le téléphone (**Android Auto masque Layby**, depuis 3.1.4).
- Envie d'essayer les nouveautés en avance ? Activez **Aide et réglages** › **Versions bêta**.

---

## Problèmes fréquents

**Layby n'apparaît pas dans Android Auto**
- Vérifiez qu'elle est cochée dans *Personnaliser le lanceur d'applications* (étape 6).
- Dans Layby › **Aide et réglages** › **Réglages avancés et aide**, regardez la **Vérification de la configuration** : s'il est écrit **Android Auto pourrait masquer Layby**, elle n'a pas été installée de la bonne façon.
- D'abord, réinstallez le même fichier Layby **avec l'installateur, par-dessus votre version** : inutile de désinstaller, rien n'est perdu. Cela suffit le plus souvent.
- Seulement si elle n'apparaît toujours pas : désinstallez Layby, allez dans Paramètres › Applications › Android Auto › Stockage et touchez **Vider le cache**, puis réinstallez avec l'installateur (étape 4). Si elle n'apparaît toujours pas, essayez **KingInstaller**.

**« Une erreur s'est produite lors de l'analyse du package » / « Android n'a pas pu analyser cet APK »**
Le fichier est incomplet. Téléchargez-le à nouveau, attendez la fin (environ 25 Mo) et ouvrez-le depuis le dossier Téléchargements.

**Du son mais un écran noir**
Ouvrez Layby une fois sur le téléphone, puis reconnectez la voiture.

**L'image disparaît quand je démarre**
C'est voulu : l'image ne s'affiche qu'à l'arrêt. Le son et les boutons du volant continuent de fonctionner.

**Un service ne se lance pas ou reste en basse qualité**
Certains services limitent la lecture dans les applis. Cela ne dépend pas de Layby.

**Ma voiture n'a pas d'écran tactile (molette ou pavé tactile uniquement)**
Activez **Aide et réglages** › **Réglages avancés et aide** › **Commandes simples** dans Layby sur le téléphone (Layby 3.1 ou plus récent), puis rouvrez Layby sur la voiture. Une surbrillance bleue se déplace sur les boutons de Layby et dans les sites : **▲ ▼** la déplacent d'une ligne, **◀ ▶** sur le côté, **✓** ouvre ce qui est en surbrillance et le bouton liste affiche les listes d'Android Auto (TV en direct, Vidéos du téléphone). Pour la déplacer simplement en tournant la molette, choisissez d'abord le bouton déplacer (quatre flèches) et appuyez dessus. Les jeux et le Mode vaisseau spatial nécessitent toujours un écran tactile.

**Layby s'est fermée toute seule**
Ouvrez-la sur le téléphone : elle affiche l'erreur avec un bouton **Copier l'erreur**. Collez-la dans un [ticket GitHub](https://github.com/macchinina/layby/issues) (le français convient), ou utilisez **Aide et réglages** › **Signaler un problème**, qui remplit pour vous les informations du téléphone.

**Pages web noires dans la voiture, mais les boutons de Layby marchent**
Sur certains téléphones, l'écran derrière le volant prive la page web de ressources. Dans Layby › **Aide et réglages**, mettez **Écran derrière le volant** sur *Demander à la voiture : non*, désactivez le fond animé, puis reconnectez la voiture.

**Le bouton suivant du volant avance dans la vidéo au lieu de passer à la suivante**
Dans **Aide et réglages** › **Boutons suivant/précédent dans les vidéos**, choisissez *Vidéo suivante*. Cela marche sur YouTube ; les autres sites continuent de sauter 30 secondes.

---

## Confidentialité

Layby est gratuite, sans publicité et sans compte. Elle envoie des statistiques d'utilisation **anonymes** (ni nom, ni e-mail, ni adresse IP), que vous pouvez désactiver dans **Aide et réglages**. Les détails sont sur la [page de confidentialité](PRIVACY.md) (en anglais).

Layby vous plaît ? Vous pouvez m'offrir un café sur [Ko-fi](https://ko-fi.com/macchinina), mais elle reste gratuite dans tous les cas.
