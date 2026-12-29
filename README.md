# 100 jours dans le désert

Serveur de la vidéo, en **Java x Bedrock** : Paper 26.3, Geyser, Floodgate et ViaVersion, plus **Desert**,
notre plugin maison qui porte la carte, la soif, la chaleur et l'histoire. Même fonctionnement que SiftSMP.

> **Attention, spoilers.** `histoire.yml` et le code révèlent tout. À ne pas ouvrir si tu joues dans la vidéo.

Le repo ne contient que les scripts, la config et le code. Le monde, les `.jar` et les logs restent sur le VPS
(`server/`, ignoré par git).

## Première installation

```bash
git clone https://github.com/newtom88/100jours.git
cd 100jours
./100jours.sh setup
./100jours.sh start
./100jours.sh cmd "desert pregenerer"
```

La prégénération crée toute la carte à l'avance, pour éviter les ralentissements pendant le tournage.
Elle reprend seule après un redémarrage. Avancement : `./100jours.sh cmd "desert statut"`, puis `./100jours.sh logs`.

Pour devenir admin, depuis `./100jours.sh console` : `op <ton-pseudo>` (Ctrl+B puis D pour sortir sans arrêter).
Quand tout le monde est là : `/desert demarrer`.

## Commandes du script

| Commande | Effet |
|---|---|
| `start` / `stop` / `restart` | Démarre / arrête / redémarre |
| `console`, `cmd "say Salut"` | Ouvre la console, envoie une commande |
| `status` / `logs` | État / journal en direct |
| `deploy` | Sauvegarde, `git pull`, compilation, redémarrage |
| `update` | Met à jour Paper et les plugins, serveur arrêté |
| `backup`, `backup-auto on` | Sauvegarde maintenant, ou chaque nuit |
| `whitelist on` / `off` | Réserve le serveur aux joueurs ajoutés |
| `reset [graine]` | Recommence sur un monde neuf, après une sauvegarde vérifiée |

## Ports

| Port | Protocole | Pour |
|---|---|---|
| 25568 | TCP | Java (`JAVA_PORT` dans `versions.env`) |
| 19142 | UDP et TCP | Bedrock (`BEDROCK_PORT` dans `versions.env`) |

À ouvrir aussi dans le pare-feu de l'hébergeur s'il en a un.

## Survie

| Action | Effet |
|---|---|
| Bouteille d'eau | +28 eau, 1 chance sur 4 d'être malade |
| Bouteille d'eau passée au four | +45 eau, sans risque |
| 2 cactus + 1 fiole | Jus de cactus, +20 eau |
| Fil en haut, cuir à gauche, à droite et en bas, fiole au centre | Gourde de 6 gorgées |
| Gourde vide, clic droit loin de l'eau | Se remplit avec les bouteilles purifiées de l'inventaire |

La nuit descend à 4 °C, midi monte à 42 °C. Le cuir protège du froid, le métal chauffe au soleil.
L'ombre, l'eau et la profondeur rafraîchissent. Un feu ou un four allumé réchauffe.

## Commandes en jeu

| Commande | Qui | Effet |
|---|---|---|
| `/carnet` | tous | Carnet de bord |
| `/desert demarrer` | admin | Lance le jour 1 et téléporte tout le monde au départ |
| `/desert statut`, `/desert jour <n>` | admin | État de l'aventure, régler le jour |
| `/desert tp <lieu>` | admin | Va à un lieu (complétion avec Tab) |
| `/desert tempete [secondes]`, `/desert calme` | admin | Déclenche ou arrête une tempête |
| `/desert eau <joueur> <0-100>`, `cle <1-4>`, `gourde` | admin | Dépannage |
| `/desert mer confirmer` | admin | Fin de l'aventure. Irréversible : `backup` avant |
| `/desert pregenerer [stop]` | admin | Génère la carte à l'avance |
| `/desert recharger` | admin | Relit `histoire.yml` |

## Régler

Sur le VPS, après le premier démarrage : `server/plugins/Desert/config.yml` (soif, températures, tempêtes, mer)
et `server/plugins/Desert/histoire.yml` (textes).

**Une fois le monde créé, ne change plus la graine ni les fichiers de `monde/`** : les zones déjà générées
ne suivraient pas, et la carte serait coupée en deux.

`outils/` contient l'aperçu de la carte vue du ciel et le réglage de l'équilibrage. Ils se compilent avec le plugin.
