# DungeonMod

Un mod **NeoForge 1.21.1** (NeoForge **21.1.231**) de **donjons instanciés**, pensé
**GUI-first** (le moins de commandes possible). Projet **totalement séparé** d'EstateMod.

> ⚠️ Mod **client ET serveur** (ajoute blocs, items, GUI).

---

## ✨ Concept (MVP)

- **Donjons = zones pré-construites** : les admins construisent le donjon à la main, puis
  délimitent la zone comme « modèle ».
- **Instanciation par réservation** : un donjon est **réservé** à un groupe à la fois
  (libéré après inactivité ou temps écoulé). Simple et fiable, pas de copie de blocs.
- **Coffres de récompense verrouillés** tant que **l'objectif** n'est pas accompli
  (ex : tuer le boss). Déverrouillage automatique à la complétion.
- **Tout passe par une GUI** : le **Noyau de Donjon** (bloc).

---

## 🧱 Compiler

> Nécessite **Java 21**.

```bash
cd DungeonMod
./gradlew build      # Linux/macOS
gradlew.bat build    # Windows
```
Jar : `build/libs/dungeonmod-0.1.0.jar` → dossier `mods/` (serveur + clients).

> Si ton Java par défaut n'est pas 21, décommente `org.gradle.java.home` dans `gradle.properties`.

---

## 🎮 Utilisation (workflow GUI)

1. **Construis ton donjon** à la main dans le monde.
2. Prends la **Baguette d'Architecte** (onglet créatif DungeonMod).
   - **Shift + clic droit** = coin 1, **clic droit** = coin 2 (ou `/dungeon pos1` / `pos2`).
3. Place un **Noyau de Donjon** et **clic droit** dessus :
   - **(Admin)** « Lier la sélection » → crée le donjon depuis ta sélection.
   - **(Admin)** « Définir l'entrée » (bloc visé), « Ajouter coffre récompense » (coffre visé),
     « Changer l'objectif ».
   - **(Joueur)** « Entrer / Lancer le donjon ».
4. **Objectif** (ex : tuer le boss) → les **coffres de récompense se déverrouillent**.
5. Le run se **réinitialise** après inactivité / temps écoulé (config), reverrouillant les coffres.

### Objectifs disponibles
- **KILL_BOSS** : tuer une entité précise (`/dungeon setobjtarget <nom> <entityId>`)
- **KILL_COUNT** : en tuer N (`/dungeon setobjcount <nom> <n>`)
- **MANUAL** : déclenché par l'admin

---

## ⌨️ Commandes (complément de la GUI)

| Commande | Rôle |
|---|---|
| `/dungeon pos1` / `pos2` | (admin) Coins de sélection |
| `/dungeon list` | Lister les donjons |
| `/dungeon reset <nom>` | (admin) Réinitialiser un run |
| `/dungeon setobjtarget <nom> <entityId>` | (admin) Cible de l'objectif |
| `/dungeon setobjcount <nom> <n>` | (admin) Nombre à tuer |

---

## ⚙️ Configuration

`world/serverconfig/dungeonmod-server.toml` : durée max d'un run, délai d'inactivité,
annonce de complétion, reverrouillage au reset.

---

## 🆕 Coffre = vrai coffre de loot (v0.2.0)

- À l'ouverture, le loot du joueur est **tiré et placé DANS le coffre** (interface 27 slots) ;
  il **reste** jusqu'à ce que le joueur le prenne. **Loot propre à chaque joueur.**
- La **config** (items modèles + %) n'est jamais consommée.
- **Lier un coffre au donjon** (pour qu'il se réinitialise avec lui) : avec la
  **Baguette d'Architecte**, **cliquez le Coffre** puis **cliquez le Noyau** → lien
  bidirectionnel. Au reset du donjon, tous les coffres liés **re-tirent** pour chaque joueur.

## 🆕 Nouveaux blocs (onglet créatif)

### 🟦 Entrée de Donjon (bloc lumineux)
- Bloc qui **émet de la lumière** (niveau 15), sert de point d'entrée.
- **Appairage par clic droit** (admin) : clic droit sur l'**Entrée** (mémorise) → clic droit
  sur le **Noyau** → les deux sont liés et l'entrée du donjon est définie automatiquement.

### 🟨 Coffre de Récompense (configurable)
- **Admin + Shift + clic droit** → ouvre la **GUI de configuration du loot** : place les
  items « modèles » dans la grille (27 slots).
- **Chance de drop par slot** : `/dungeon chestchance <slot 0-26> <pourcentage 0-100>`
  (visez le coffre). Défaut : 100%.
- **Verrouillage par objectif** activable/désactivable : `/dungeon chestlock <true/false>`
  (visez le coffre). Si verrouillé, le coffre ne s'ouvre qu'une fois l'objectif accompli.
- **Loot par joueur** : chaque joueur fait **son propre tirage** (une fois par run). À
  l'ouverture (clic droit), chaque item modèle est tiré selon son %.
- Les tirages sont **réinitialisés** quand le run du donjon se réinitialise.

## 🗺️ Pistes post-MVP

- Support **groupes/équipes** (réservation par équipe, pas juste par joueur).
- **Vraie instanciation** par copie de structure dans une dimension dédiée.
- Plus de types d'objectifs (interrupteurs, collecte, vague de mobs…).
- File d'attente quand un donjon est occupé.
- Récompenses configurables par GUI (loot tables).
