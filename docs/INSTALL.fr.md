# Installer Layby

**Autres langues :** [English](INSTALL.md) · [Italiano](INSTALL.it.md) · [Español](INSTALL.es.md) · [Deutsch](INSTALL.de.md) · [Polski](INSTALL.pl.md) · [Türkçe](INSTALL.tr.md) · [العربية](INSTALL.ar.md)

Ce guide vous accompagne pas à pas : de la préparation du téléphone jusqu'à l'affichage de Layby sur l'écran de la voiture. Comptez environ 10 minutes.

> **À l'arrêt uniquement.** Layby masque les vidéos et les pages web dès que la voiture roule (le son continue). Cela ne peut pas être désactivé : c'est voulu.

---

## Ce qu'il vous faut

- Un téléphone **Android 8.0 ou plus récent** avec **Android Auto** (filaire ou sans fil).
- Une connexion internet pour télécharger le fichier (environ 25 Mo).
- Une appli « installateur » pour qu'Android Auto accepte Layby (voir étape 2). Les plus utilisées sont **AA Enabler**, **UnknownAuto** et **KingInstaller**.

### Pourquoi un installateur spécial ?

Android Auto n'affiche que les applis qui semblent installées depuis le Play Store. Layby n'est pas sur le Play Store (Google n'accepte pas pour l'instant les applis vidéo et web pour Android Auto sur téléphone). Si vous installez le fichier en le touchant simplement, Layby fonctionne sur le téléphone mais **n'apparaît pas dans la voiture**. Les installateurs ci-dessus l'installent de façon à ce qu'Android Auto l'accepte.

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
| **AA Enabler** | payant | très utilisé, simple |
| **UnknownAuto** | gratuit | fonctionne sur la plupart des téléphones |
| **KingInstaller** | gratuit | essayez-le si les autres ne marchent pas (son mode Shizuku fonctionne sur plus de téléphones) |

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

## Mises à jour

- Layby vous prévient quand une nouvelle version sort.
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

---

## Confidentialité

Layby est gratuite, sans publicité et sans compte. Elle envoie des statistiques d'utilisation **anonymes** (ni nom, ni e-mail, ni adresse IP), que vous pouvez désactiver dans **Aide et réglages**. Les détails sont sur la [page de confidentialité](PRIVACY.md) (en anglais).

Layby vous plaît ? Vous pouvez m'offrir un café sur [Ko-fi](https://ko-fi.com/macchinina), mais elle reste gratuite dans tous les cas.
