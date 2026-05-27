# WALL-E Android App — Contexte pour Claude Code

> Lire en priorité au début de chaque session.

---

## Projet en une phrase

App Android (Kotlin/Compose) pour contrôler des prises d'escalade connectées en BLE. L'app scanne Firebase pour récupérer les routes, se connecte en BLE à la prise hôte, envoie la trame de route, puis gère le chrono d'escalade via notifications BLE.

## Repo

```
https://github.com/FrozenBlaze69/WALL-E
Branche de travail : main
```

---

## Architecture des fichiers

```
app/src/main/java/fr/isen/valentin/wall_e/
├── ble/
│   ├── BleRepository.kt          → scan, connect GATT, write, notifications
│   ├── BleConnectionViewModel.kt → logique BLE + état UI
│   └── GattEvent.kt              → sealed class des événements GATT
├── AdminScreen.kt + AdminViewModel.kt   → gestion admin Firebase
├── BleConnectScreen.kt                  → écran de connexion BLE (scanning/connecting/sending)
├── LoginScreen.kt + LoginViewModel.kt   → auth Firebase
├── MainActivity.kt                      → navigation NavHost
├── ProfileScreen.kt                     → profil utilisateur
├── QrScannerScreen.kt                   → scanner QR code salle
├── RouteScreen.kt + RoutesViewModel.kt  → liste des routes Firebase
└── ui/theme/                            → couleurs, thème, typo
```

---

## Fichiers autorisés

### À créer
```
app/src/main/java/fr/isen/valentin/wall_e/RouteActiveScreen.kt
```

### À modifier
```
app/src/main/java/fr/isen/valentin/wall_e/ble/BleConnectionViewModel.kt
app/src/main/java/fr/isen/valentin/wall_e/MainActivity.kt
```

### NE JAMAIS TOUCHER
```
BleRepository.kt (sauf si bug avéré)
GattEvent.kt
LoginScreen.kt / LoginViewModel.kt
AdminScreen.kt / AdminViewModel.kt
ProfileScreen.kt
QrScannerScreen.kt
RouteScreen.kt / RoutesViewModel.kt
ui/theme/
```

---

## Protocole BLE (ce que l'app doit faire)

### Connexion
1. Scanner par nom BLE `WE-XX` (XX = host_id extrait de la trame)
2. Se connecter en GATT
3. Écrire sur **Service[2] / Characteristic[0]** (write)
4. S'abonner aux notifications sur **Service[2] / Characteristic[1]**

### Séquence d'envoi de trame
```
1. Écrire [0x90]           → signale début de trame
2. Attendre 200ms
3. Écrire [trame_complète] → trame binaire de la route
4. S'abonner aux notifs
```

### Commandes envoyées (App → Prise)
| Bytes | Action |
|-------|--------|
| `0x90` | Début de trame |
| `trame` | Trame complète de la route |
| `0x55` | Stop chrono + broadcast STOP (éteint toutes les prises) |

### Notifications reçues (Prise → App)
| Bytes | Signification |
|-------|---------------|
| `0xAA` | Chrono démarré (grimpeur a lâché la prise de départ) |
| `0x55 + 4B big-endian` | Chrono arrêté + durée en ms |
| `0xCC` | OK générique |
| `0xCD` | Erreur générique |

### Format trame de route
```
[route_id 2B big-endian][force 1B][count 1B]
puis count × [hold_id 2B ASCII][config 1B]
config : bit7 = is_host | bits0..6 = role (1=START 2=STOP 3=HOLD)
```

---

## Firebase Firestore

Structure :
```
salles/{salleName}/parcours/{parcoursId}
  → nom: String
  → difficulté: String
  → trame: String (hex, ex: "000014023031813032 02")
salles/{salleName}/admins/{uid}
  → (existence = est admin)
users/{uid}
  → email, role
```

---

## Navigation

```
login → scanner → routes/{salleName} → ble_connect → route_active
                                     ↘ profile
login → admin/{salleName}
```

---

## Règles impératives

1. **Kotlin/Compose uniquement** — pas de XML layouts
2. **StateFlow pour l'état UI** — pas de LiveData
3. **BleRepository ne contient que le bas niveau BLE** — toute la logique métier est dans BleConnectionViewModel
4. **Ne jamais bloquer le main thread** — les opérations BLE sont asynchrones via callbacks
5. **Context** : BleRepository reçoit le context dans son constructeur, pas besoin de le passer aux méthodes

---

## État d'avancement

```
[x] Login / inscription Firebase
[x] Scanner QR code → navigation vers la salle
[x] Liste des routes depuis Firebase
[x] Scan BLE par nom WE-XX
[x] Connexion GATT + envoi trame (0x90 + trame)
[x] Subscribe aux notifications
[x] Écran BleConnectScreen (scanning/connecting/sending/done/error)
[x] Navigation ble_connect → route_active après envoi trame (popUpTo ble_connect inclusive)
[x] RouteActiveScreen (écran chrono)
[x] Gestion notification 0xAA (isTimerRunning = true, timer local mm:ss.SSS)
[x] Gestion notification 0x55 + durée 4B (stop timer, afficher temps firmware mm:ss.SSS)
[x] Envoi 0x55 au disconnect (broadcast STOP aux prises)
[x] routeDifficulty dans BleUiState et startRouteConnection()
[x] Bouton "Nouveau départ" (resetTimer) après fin de chrono, sans quitter la voie
```

---

## Notes techniques importantes

### Parsing durée 0x55
Le firmware envoie 5 bytes : `[0x55, dur>>24, dur>>16, dur>>8, dur]`
```kotlin
if (event.value.size >= 5) {
    val ms = ((event.value[1].toLong() and 0xFF) shl 24) or
             ((event.value[2].toLong() and 0xFF) shl 16) or
             ((event.value[3].toLong() and 0xFF) shl 8) or
              (event.value[4].toLong() and 0xFF)
}
```

### Extraction host_id depuis la trame
```kotlin
val count = trameBytes[3].toInt() and 0xFF
for (i in 0 until count) {
    val offset = 4 + (i * 3)
    val config = trameBytes[offset + 2].toInt() and 0xFF
    if (config and 0x80 != 0) {
        hostId = String(trameBytes, offset, 2, Charsets.US_ASCII)
        break
    }
}
```

### Couleurs du thème
```kotlin
PrimaryYellow = Color(0xFFF4C522)
BackgroundDark = Color(0xFF222224)
SurfaceDark   = Color(0xFF141415)
TextGray      = Color(0xFFA0A0A0)
```

---

## Notes de session

*(Ajouter ici les blocages, décisions techniques, observations importantes)*
