# Data Catalog & XML Schema Reference

> **Purpose:** Complete inventory of all declarative XML game data under [`open-ig/data/generic/`](file:///Users/kovacslorant/Projects/imperiums-galactica/open-ig/data/generic/) — buildings, technology tree, factions, galaxy planets, weapons/projectiles, traits, in-battle radio chats, and XSD schemas — for balancing, modding, or savegame tooling.

---

## 1. XML Schemas (`data/generic/schemas/`)

All 15 campaign XML formats are formally validated by XSD schemas in [`open-ig/data/generic/schemas/`](file:///Users/kovacslorant/Projects/imperiums-galactica/open-ig/data/generic/schemas/):
`battle.xsd`, `bridge.xsd`, `buildings.xsd`, `chat.xsd`, `definition.xsd`, `diplomacy.xsd`, `galaxy.xsd`, `planets.xsd`, `planets_old.xsd`, `players.xsd`, `scripting.xsd`, `talks.xsd`, `tech.xsd`, `test.xsd`, `walks.xsd`.

---

## 2. Buildings Catalog (`buildings.xml` — 45 Buildings)

Source: [`open-ig/data/generic/campaign/main/buildings.xml`](file:///Users/kovacslorant/Projects/imperiums-galactica/open-ig/data/generic/campaign/main/buildings.xml)

| Category | Building IDs |
| :--- | :--- |
| **Core & Housing (4)** | `ColonyHub`, `PrefabHousing`, `ApartmentBlock`, `Arcology` |
| **Power & Food (6)** | `NuclearPlant`, `FusionPlant`, `SolarPlant`, `WaterVaporator`, `HydroponicFoodFarm`, `PhoodFactory` |
| **Production Factories (3)** | `SpaceshipFactory`, `EquipmentFactory`, `WeaponFactory` |
| **Research Labs (5)** | `CivilDevCenter`, `MechanicalDevCenter`, `ComputerDevCenter`, `AIDevCenter`, `MilitaryDevCenter` |
| **Economy & Spaceports (4)** | `TradersSpaceport`, `MilitarySpaceport`, `Bank`, `TradeCenter` |
| **Civic Services (4)** | `Hospital`, `PoliceStation`, `PoliceStation2`, `FireBrigade` |
| **Morale & Social (5)** | `RecreationCenter`, `Park`, `Church`, `Bar`, `Stadium` |
| **Radars & Intel (4)** | `RadarTelescope`, `FieldTelescope`, `PhasedTelescope`, `SpyCenter` |
| **Defense & Fortifications (10)** | `Bunker`, `IonProjector`, `PlasmaProjector`, `ParticleProjector`, `MesonProjector`, `InversionShield`, `HyperShield`, `Barracks`, `Fortress`, `Stronghold` |

---

## 3. Technology Tree (`tech.xml` — 198 Tech Items)

Source: [`open-ig/data/generic/campaign/main/tech.xml`](file:///Users/kovacslorant/Projects/imperiums-galactica/open-ig/data/generic/campaign/main/tech.xml)  
Each `<item>` specifies `id`, `category`, `level` (0–6), `research-cost`, `production-cost`, `race`, required lab counts (`civil`, `mech`, `comp`, `ai`, `mil`), prerequisites, and equipment `<slot>` definitions.

| Subcategory | Count | Key Player / Notable Tech IDs (Unlock Level) |
| :--- | :---: | :--- |
| `SPACESHIPS_FIGHTERS` | 45 | `Fighter1`(L0)–`Fighter6`(L5) + alien/pirate variants (`Garthog*`, `Dargslan*`, `Morgath*`, `Ecalep*`, `Sullep*`, `Ychom*`, `Dribs*`, `Pirate*`) |
| `SPACESHIPS_CRUISERS` | 45 | `Destroyer1`(L0)–`Destroyer3`(L4), `Cruiser1`(L2)–`Cruiser3`(L5), `TradersFreight1–3`(L0) + alien destroyers |
| `SPACESHIPS_BATTLESHIPS` | 33 | `Battleship1`(L3)–`Battleship3`(L5), `ColonyShip`(L4), `Flagship`(L6) + alien battleships |
| `SPACESHIPS_SATELLITES` | 5 | `Satellite`(L0), `SpySatellite1`(L3), `SpySatellite2`(L4), `Hubble2`(L4), `Hubble1`(L6) |
| `SPACESHIPS_STATIONS` | 5 | `SpaceStation1`(L3), `OrbitalFactory`(L3), `SpaceStation2`(L4), `SpaceStation3`(L5), `SpaceStation3Alien`(L5) |
| `EQUIPMENT_HYPERDRIVES` | 9 | `HyperDrive1`(L0), `HyperDrive2`(L3), `HyperDrive3`(L4), `HyperDrive4`(L4), `HyperDrive5`(L5), `DargslanHyperDrive5`(L6), `HyperDriveTrader1–3`(L0) |
| `EQUIPMENT_SHIELDS` | 4 | `Shield1`(L0), `Shield2`(L4), `Shield3`(L4), `Shield4`(L5) |
| `EQUIPMENT_RADARS` | 3 | `Radar1`(L0), `Radar2`(L3), `Radar3`(L4) |
| `EQUIPMENT_MODULES` | 4 | `ECM1`(L4), `ECM2`(L4), `Storage1`(L3), `Storage2`(L4) |
| `WEAPONS_LASERS` | 6 | `Laser1`(L0), `Laser2`(L3), `Laser3`(L4), `Laser3Alien`(L4), `Laser4`(L4), `Laser4Alien`(L4) |
| `WEAPONS_CANNONS` | 4 | `IonCannon`(L3), `PlasmaCannon`(L4), `ParticleCannon`(L4), `MesonCannon`(L5) |
| `WEAPONS_PROJECTILES` | 6 | `Bomb1`(L0), `Bomb2`(L4), `VirusBomb`(L4), `Rocket1`(L0), `Rocket2`(L4), `MultiheadedRocket`(L4) |
| `WEAPONS_TANKS` | 6 | `LightTank`(L0), `MediumTank`(L3), `HeavyTank`(L4), `Behemoth`(L5), `DargslanSelfRepairTank`(L4), `MorgathKamikazeTank`(L4) |
| `WEAPONS_VEHICLES` | 8 | `RadarCar`(L0), `RocketLauncher1`(L3), `RocketLauncher2`(L4), `DribsParalizer`(L4), `EcalepRocketJammer`(L4), `GarthogRadarJammer`(L4), `SullepArtillery`(L4), `YchomMineLayer`(L4) |
| `BUILDINGS_*` | 15 | Civil (3): `SolarPlant`, `PhoodFactory`, `TradeCenter` · Guns (3): `Plasma/Particle/MesonProjector` · Military (6): `Inversion/HyperShield`, `Fortress`, `Stronghold`, `Bunker`, `SpyCenter` · Radars (3): `Radar/Field/PhasedTelescope` |

---

## 4. Factions (`players.xml` — 12 Players) & Galaxy (`planets.xml` — 105 Planets)

Source: [`players.xml`](file:///Users/kovacslorant/Projects/imperiums-galactica/open-ig/data/generic/campaign/main/players.xml), [`planets.xml`](file:///Users/kovacslorant/Projects/imperiums-galactica/open-ig/data/generic/campaign/main/planets.xml), [`galaxy.xml`](file:///Users/kovacslorant/Projects/imperiums-galactica/open-ig/data/generic/campaign/main/galaxy.xml).

| Player ID | Race | AI Mode | Starting Credits | Initial Stance | War Threshold | Color (ARGB) |
| :--- | :--- | :--- | :---: | :---: | :---: | :--- |
| `Empire` | `human` | `NONE` (Human) | `32,000` | `50` | — | `#FFFCB000` |
| `Garthog` | `garthog` | `DEFAULT` | `100,000` | `40` | `98` | `#FFFC2828` |
| `Dargslan` | `dargslan` | `DEFAULT` | `100,000` | `10` | `90` | `#FF009800` |
| `Morgath` | `morgath` | `DEFAULT` | `100,000` | `40` | — | `#FFFCFCFC` |
| `Ychom` | `ychom` | `DEFAULT` | `32,000` | `40` | — | `#FF00FFFF` |
| `Dribs` | `dribs` | `DEFAULT` | `100,000` | `40` | — | `#FFFC00FC` |
| `Sullep` | `sullep` | `DEFAULT` | `100,000` | `40` | — | `#FFFCFC58` |
| `Ecalep` | `ecalep` | `DEFAULT` | `100,000` | `40` | — | `#FFB0FC6C` |
| `FreeTraders` | `human` | `DEFAULT` | `100,000` | `50` | — | `#FF3C3CFC` |
| `FreeNations` | `human` | `DEFAULT` | `100,000` | `50` | — | `#FF94A4FC` |
| `Pirates` | `pirates` | `PIRATES` | `100,000` | `10` | — | `#FF95416E` |
| `Traders` | `traders` | `TRADERS` | `0` | `100` | — | `#FFA7A7A7` |

- **Galaxy Map (`105` planets across `7` surface types):** `rocky` (19), `earth` (18), `desert` (17), `frozen` (16), `liquid` (16), `cratered` (10), `neptoplasm` (9). Surface layouts live in `data/generic/campaign/main/surfaces/` (59 map templates).

---

## 5. Combat Projectiles (`battle.xml`), Radio Chats (`chat.xml`) & Traits (`traits.xml`)

### 5.1 Projectiles (`battle.xml` — 14 Projectiles, 128 Space Entities)

| Projectile ID | Mode | Damage | Cooldown (ms) | Range |
| :--- | :--- | :---: | :---: | :---: |
| `Laser1` / `Laser2` / `Laser3` / `Laser4` | `BEAM` | `5` / `10` / `15` / `20` | `1000` / `900` / `700` / `800` | `180` / `200` / `220` / `240` |
| `Ion` / `Plasma` / `Particle` / `Meson` | `BEAM` | `20` / `25` / `35` / `40` | `1200` / `1100` / `1000` / `1100` | `300` / `320` / `340` / `360` |
| `Rocket1` / `Rocket2` / `MultiheadedRocket` | `ROCKET` / `MULTI_ROCKET` | `400` / `700` / `900` | `1500` | Unlimited (`-1`) |
| `Bomb1` / `Bomb2` / `VirusBomb` | `BOMB` / `VIRUS` | `1000` / `3400` / `4600` | `1500` | Unlimited (`-1`) |

### 5.2 Space Radio Chats (`chat.xml` — 63 Dialogue Trees)
- **Merchant encounters (8):** `chat.merchant1`–`chat.merchant8`
- **Campaign mission encounters (23):** `chat.mission-2..21.*`, `chat.virus.m12.1–2`
- **Quarantine & blockade intercepts (32):** `chat.virus.incoming/outgoing.1–8`, `chat.blockade.incoming/outgoing.1–8`

### 5.3 Skirmish & Faction Traits (`traits.xml` — 25 Concrete Traits)
Source: [`open-ig/data/generic/traits.xml`](file:///Users/kovacslorant/Projects/imperiums-galactica/open-ig/data/generic/traits.xml)  
Pairs positive/negative point-buy perks (`cost` from `-10` to `+5`):
- `PreWarp` (`-10`, val `6`) · `ShipBuilder`/`ShipMocker` (`±1`, `125`/`75`) · `EquipmentBuilder`/`EquipmentMocker` (`±1`, `125`/`75`) · `WeaponBuilder`/`WeaponMocker` (`±1`, `125`/`75`)
- `Fertile`/`Infertile` (`±2`, `±50%`) · `BankMastery`/`MonetaryAnalphabetism` (`±3`, `±33%`) · `Turtle`/`Jelly` (`±2`, `±15%`) · `WeaponMastery`/`RocksAndSticks` (`±3`, `±15%`)
- `MasterScientists`/`SlowComprehension` (`±3`, `-33%`/`+33%`) · `Astronomers` (`+1`) / `MasterAstronomy` (`+5`) · `FantasticNegotiator`/`Undiplomatic` (`±1`, `±50%`)
- `Engineers` (`+2`) · `CombatEngineers` (`+4`) · `NoSurrender` (`0`, val `0`) / `YesSurrender` (`-1`, val `50`)

---

## 6. Savegame Format (`save/<profile>/*.xml.gz`)
- Every savegame is a GZIP-compressed XML tree written by `World.saveState()` (`XElement`):
  - Root `<world>` attributes: `time`, `level`, `difficulty`, `skirmish`, `current-talk`, `allow-record-message`.
  - Child blocks: `<players>` (credits, traits, diplomacy relations, available/active research, production lines, black market, fleets, inventory), `<planets>` (owner, population, morale, tax, quarantine, buildings, surface roads, satellites), `<scripting>` (serialized `Mission1`–`Mission27` stages and timers), `<statistics>`, and `<pending-battles>`.
