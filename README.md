# Worms: Trinxeres 🪱💥

[![Platform](https://img.shields.io/badge/Platform-Android-3DDC84?logo=android&logoColor=white)](https://www.android.com/)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.2-7F52FF?logo=kotlin&logoColor=white)](https://kotlinlang.org/)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-BOM%202024.09.00-4285F4?logo=jetpackcompose&logoColor=white)](https://developer.android.com/jetpack/compose)
[![minSdk](https://img.shields.io/badge/minSdk-31%20(Android%2012)-brightgreen)](https://developer.android.com/about/versions/12)
[![Gradle](https://img.shields.io/badge/Gradle-9.2.1-02303A?logo=gradle&logoColor=white)](https://gradle.org/)
[![AGP](https://img.shields.io/badge/Android%20Gradle%20Plugin-9.0.1-3DDC84?logo=gradle&logoColor=white)](https://developer.android.com/build/releases/gradle-plugin)
[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)
[![GitHub last commit](https://img.shields.io/github/last-commit/jbellve2/wormsAndroidIA)](https://github.com/jbellve2/wormsAndroidIA/commits/master)
[![GitHub repo size](https://img.shields.io/github/repo-size/jbellve2/wormsAndroidIA)](https://github.com/jbellve2/wormsAndroidIA)
[![GitHub stars](https://img.shields.io/github/stars/jbellve2/wormsAndroidIA)](https://github.com/jbellve2/wormsAndroidIA/stargazers)

> **Worms: Trinxeres** és un joc d'artilleria per torns a l'estil del Worms clàssic, fet per a Android amb Kotlin i Jetpack Compose. Apunta amb angle i força, tria l'arma, vigila el vent i destrueix el terreny per eliminar els tres cucs de la màquina abans que ella t'elimini a tu.

Tota la interfície i els textos del joc són en català.

---

## 📸 Captures de pantalla

### Menú principal
Selecció de dificultat, instruccions i vista prèvia del camp de batalla.

![Menú principal](images/01-menu.png)

### Partida en joc
HUD amb la vida dels equips i el vent, camp de batalla amb trajectòria prevista i controls d'angle, força, armes i tret.

![Partida en joc](images/02-joc.png)

---

## ✨ Característiques

- **Torns contra la màquina**: el teu equip (*Els Blaus*) contra la IA (*La Màquina*), tres cucs per bàndol.
- **Apunt amb angle i força**: ajusta'ls amb les barres lliscants, els botons `−`/`+` o arrossegant directament sobre el camp de batalla.
- **Direcció de tret**: gira el llançament cap a l'esquerra o la dreta.
- **Tres armes** amb munició limitada i comportament propi.
- **Vent variable** a cada torn, amb vent real que desvia els projectils.
- **Terreny totalment destructible**: els cràters canvien el relleu i els cucs hi cauen, rellisquen o es fan mal.
- **Dany per explosió, impacte directe i caiguda**, amb números flotants, partícules, cràters i sacsejada de pantalla.
- **Tres nivells de dificultat** (Fàcil, Normal i Difícil).
- **Cucs amb personalitat**: noms, casc, barres de vida i làpides per als eliminats.
- **Interfície immersiva** en horitzontal, amb pausa, pantalla de resultats i estadístiques de precisió.

---

## 🎮 Com es juga

1. **Ajusta l'angle i la força** amb els controls inferiors o arrossegant el dit pel camp de batalla (el tret surt apuntant cap a on arrossega el dit).
2. **Tria l'arma** abans de disparar.
3. **Prem `DISPARA!`** i mira com el projectil vola, rebota o explota.
4. Quan el teu tret acabi, serà el torn de la màquina: veuràs com apunta i dispara.
5. **Elimina els tres cucs de la màquina** abans que ella elimini els teus. Si es queden sense cucs, guanyes.

Consell: el punt de mira de la trajectòria es retalla a la vora del camp, però el projectil pot sortir volant per dalt de la pantalla. Mira els punts grocs per corregir el tir següent.

### Armes

| Arma | Munició | Dany màxim | Radi d'explosió | Velocitat | Particularitats |
| --- | :---: | :---: | :---: | :---: | --- |
| **Bazuca** | ∞ | 48 | 54 | 760 | Impacte directe, sense rebot |
| **Granada** | 3 | 64 | 64 | 660 | Rebota al terreny i explota amb metxa de 2,2 s |
| **Coet** | 1 | 82 | 78 | 840 | Més potent, més ràpid i més afectat pel vent |

El dany depèn de la distància a l'explosió: com més a prop, més mal. Un impacte directe amb la bazuca o el coet fa tot el dany possible.

### Dificultats

| Dificultat | Com juga la màquina |
| --- | --- |
| **Fàcil** | Falla més: ±7,5° d'angle i ±11 de força |
| **Normal** | Un duel equilibrat: ±2,8° i ±5 |
| **Difícil** | Tirs gairebé perfectes: ±0,7° i ±1,4 |

La IA prova una graella de combinacions d'angle, força, direcció i arma amb el mateix motor de simulació que el joc real, puntua cada explosió i afegeix un petit error segons la dificultat.

---

## 🏗️ Arquitectura del projecte

El projecte separa la lògica del joc de la interfície:

- **`game/`** — motor pur en Kotlin, determinista i comprovable amb tests unitaris (no depèn d'Android):
  - `GameModels.kt`: models, constants, armes, dificultats i estats.
  - `Terrain.kt`: terreny per mapa d'alçades amb relleu, penyals i cràters.
  - `ProjectileOps.kt`: física del projectil (vent, gravetat, rebots, metxa, col·lisions) compartida entre el joc i la IA.
  - `GameEngine.kt`: regles de torns, fases, dany, càrrega de la IA i publicació d'instantanis (`GameSnapshot`).
- **`ui/`** — interfície amb Jetpack Compose:
  - `WormsGameApp.kt`: navegació entre menú i partida.
  - `MenuScreen.kt`: pantalla d'inici amb dificultat i instruccions.
  - `GameScreen.kt`: bucle de joc a 60 fps, estat de pausa i overlays.
  - `ArenaCanvas.kt` i `ArenaRenderer.kt`: dibuix del camp de batalla amb capes estàtiques en memòria cau (cel, muntanyes, terreny) per estalviar feina a cada fotograma.
  - `Hud.kt`: barres d'equip, vent, pausa, rètols de torn, pausa i final de partida.
  - `Controls.kt`: barres d'angle i força, armes, botó de dispar.
  - `GamePalette.kt`: paleta de colors i mesures del joc.

```
app/src/main/java/vicent/bellver/worms/
├── MainActivity.kt
├── game/
│   ├── GameEngine.kt
│   ├── GameModels.kt
│   ├── ProjectileOps.kt
│   └── Terrain.kt
└── ui/
    ├── ArenaCanvas.kt
    ├── ArenaRenderer.kt
    ├── Controls.kt
    ├── GamePalette.kt
    ├── GameScreen.kt
    ├── Hud.kt
    ├── MenuScreen.kt
    ├── WormsGameApp.kt
    └── theme/
        ├── Theme.kt
        └── Type.kt
```

### Detalls tècnics

- **Llenguatge**: Kotlin 2.2
- **Interfície**: Jetpack Compose (BOM 2024.09.00) + Material 3
- **Compilació**: Android Gradle Plugin 9.0.1, Gradle 9.2.1, `compileSdk` 36.1, `targetSdk` 36
- **Dispositiu mínim**: Android 12 (API 31)
- **Orientació**: horitzontal forçada (`sensorLandscape`) i mode immersiu
- **Món lògic**: 360 unitats d'alçada; l'amplada s'adapta a la proporció de la pantalla
- **Sense dependències externes de joc**: tot el dibuix es fa amb el Canvas de Compose
- **APK de release optimitzada amb R8**: ~1,4 MB enfront dels ~24 MB de la build de debug

---

## 🚀 Compilar i executar

### Requisits

- Android Studio amb suport per a AGP 9.0.1 (o JDK 17+ i Android SDK amb API 36)
- Un emulador o dispositiu Android 12 o superior

### Des de la línia d'ordres

```powershell
# Compila l'APK de depuració
.\gradlew.bat assembleDebug

# Executa els tests unitaris del motor
.\gradlew.bat testDebugUnitTest

# Instal·la'l en un emulador o dispositiu connectat
.\gradlew.bat installDebug
```

L'APK de depuració es genera a `app/build/outputs/apk/debug/app-debug.apk` (uns 24 MB, sense optimitzar; és normal en builds de debug).

També pots obrir el projecte directament amb Android Studio i prémer **Run**.

### APK lleugera (release)

```powershell
.\gradlew.bat assembleRelease
```

Genera `app/build/outputs/apk/release/app-release.apk`, que només pesa **~1,4 MB** (unes 18 vegades menys que la de depuració). La build de release té activades aquestes optimitzacions a `app/build.gradle.kts`:

- **R8 (`isMinifyEnabled = true`)**: elimina el codi de Kotlin, Compose i les llibreries que no es fan servir i ofusca els noms.
- **Encongiment de recursos (`isShrinkResources = true`)**: treu els recursos, imatges i traduccions no referenciats.
- **Signatura de proves**: la release es signa amb la clau de depuració per poder-la instal·lar directament. Per publicar a Google Play, cal substituir-la per una clau de release pròpia (i millor encara, publicar un **Android App Bundle** amb `.\gradlew.bat bundleRelease`).

Per instal·lar-la en un emulador o dispositiu connectat:

```powershell
adb install -r app/build/outputs/apk/release/app-release.apk
```

---

## 🧪 Tests

Els tests unitaris de `app/src/test/java/vicent/bellver/worms/GameEngineTest.kt` comproven, entre altres coses:

- Que el terreny és determinista i que els cràters el modifiquen correctament.
- Que una bazuca amb impacte directe fa el dany esperat.
- Que la granada rebota, explota amb la metxa i gasta munició.
- Que el torn de la màquina no sobreescriu l'apunt del jugador.
- Que una partida sencera contra la IA difícil arriba al final i que la IA encerta cops.

```powershell
.\gradlew.bat testDebugUnitTest
```

---

## 🗺️ Idees per a futures versions

- Efectes de so i música.
- Més armes (per exemple, atac aeri o mina).
- Mapa amb més relleu i decoració.
- Mode de dos jugadors en el mateix dispositiu.

---

## 📄 Llicència

Aquest projecte es publica sota la llicència [MIT](LICENSE).

Copyright © 2026 Vicent Bellver
