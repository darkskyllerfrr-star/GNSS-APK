# GNSS-APK

Application Android native en Java qui lit le provider GPS/GNSS et affiche un compteur de vitesse, une carte OpenStreetMap et un skyplot des constellations.

## Fonctionnalités

- Onglets Vitesse, Carte et Constellations.
- Vitesse instantanée en km/h et en nœuds avec cadran progressif de 0 à 250 km/h.
- Latitude, longitude, altitude et précision affichées.
- Carte OpenStreetMap avec position et zoom multitouch.
- Skyplot des satellites GPS, GLONASS, Galileo, BeiDou, QZSS, NavIC et SBAS avec compteurs.
- Fallback vers la localisation réseau si aucun fix satellite n’est disponible, avec source affichée.
- Calcul de la vitesse à partir de la distance et du temps si le provider ne fournit pas de vitesse.
- Demande des permissions de localisation au premier lancement.
- Tuiles OSM téléchargées via Internet ; aucune position n’est enregistrée.
- Le RTK temps réel n’est pas inclus : il nécessite un récepteur GNSS externe compatible et un flux RTCM/NTRIP.

## Compiler

Prérequis : JDK 17 ou supérieur et SDK Android API 34.

```bash
export ANDROID_HOME=$HOME/Android/Sdk
./gradlew assembleDebug
```

L’APK de debug est généré dans `app/build/outputs/apk/debug/app-debug.apk`.

## Installer

Un APK de debug précompilé est disponible dans `artifacts/GNSS-APK-debug.apk`.

```bash
adb install -r artifacts/GNSS-APK-debug.apk
```

Sa somme SHA-256 est dans `artifacts/SHA256SUMS.txt`. Cet APK est signé avec la clé de debug et ne doit pas être utilisé comme version de production.

Android 8.0 ou supérieur est requis. Activez la localisation GPS et acceptez l’autorisation de localisation pour afficher les données GNSS. Une connexion Internet est nécessaire pour charger les tuiles OSM.
