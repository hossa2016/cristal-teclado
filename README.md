# Cristal

Teclado para Android con teclas de cristal líquido, predicción de palabras y emojis. Todo se procesa en el teléfono: lo que escribes no sale de él.

## Instalar en tu teléfono

1. En el teléfono, abre **Releases → Última versión** de este repositorio y descarga `cristal-teclado.apk`.
2. Ábrelo y permite instalar apps de origen desconocido si Android lo pide.
3. Abre la app **Cristal** y sigue los dos pasos: activar el teclado y elegirlo.

Cada cambio que se sube a `main` compila un APK nuevo automáticamente (pestaña **Actions**). Se instala encima del anterior sin desinstalar.

## Qué hace la versión 0.1

- Teclas de cristal: se hunden con rebote, muestran una onda al tocar y reflejan una luz que sigue la inclinación del teléfono.
- Fondo vivo con desenfoque (Android 12+) y ondulación por shader AGSL (Android 13+). En equipos más viejos se ve translúcido sin efectos.
- Predicción en español: completa palabras, corrige acentos olvidados y errores de una letra, sugiere la siguiente palabra y aprende tu vocabulario.
- Acentos manteniendo pulsada la vocal y deslizando; doble espacio pone punto.
- Panel de emojis con recientes.
- Pantalla de ajustes: 5 fondos, desenfoque, transparencia, ondulación, brillo, cristal claro u oscuro y vibración.
- Sin sugerencias ni aprendizaje en campos de contraseña.

## Estructura

```
app/src/main/java/com/cristal/teclado/
├── Glass.kt            fondos, ajustes guardados y efectos de cristal (blur + AGSL)
├── MainActivity.kt     pantalla de configuración
└── ime/
    ├── CristalIME.kt   servicio de teclado: envía texto a la app, autocorrección, sensores
    ├── KeyboardUi.kt   interfaz en Jetpack Compose: teclas, sugerencias, emojis
    ├── Keys.kt         distribución de teclas y emojis
    └── Predictor.kt    motor de predicción y aprendizaje
app/src/main/assets/dict_es.txt   diccionario base (ordenado por frecuencia)
```

## Compilar en tu computadora

Abre la carpeta con Android Studio, o ejecuta:

```
./gradlew assembleDebug
```

## Próximos pasos

- Diccionario más grande y modelo de siguiente palabra.
- GIFs, escritura deslizando y dictado por voz.
- Probar el desenfoque de la app de fondo detrás del teclado.

La firma `app/debug.keystore` es solo para pruebas. Para publicar en Play Store hay que crear una llave propia y guardarla fuera del repositorio.
