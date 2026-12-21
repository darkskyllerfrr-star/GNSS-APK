# GNSS-APK

Application Android native en Java qui lit le provider GPS/GNSS et affiche un compteur de vitesse.

## Fonctionnalités

- Vitesse instantanée en km/h et en nœuds.
- Cadran progressif de 0 à 250 km/h.
- Latitude, longitude, altitude et précision affichées.
- Fallback vers la localisation réseau si aucun fix satellite n’est disponible, avec source affichée.
- Calcul de la vitesse à partir de la distance et du temps si le provider ne fournit pas de vitesse.
- Demande des permissions de localisation au premier lancement.
- Aucune permission Internet et aucun enregistrement des positions.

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

Android 8.0 ou supérieur est requis. Activez la localisation GPS et acceptez l’autorisation de localisation pour afficher les données GNSS.
