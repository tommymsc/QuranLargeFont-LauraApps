# Quran Amharic Offline 0.7.0

Prototipo Android de LauraApps. Instala la variante de prueba en com.lauraapps.quranamharic.preview7. El texto funciona sin internet. El audio en línea usa EveryAyah. La versión de prueba solo usa anuncios de demostración opcionales desde Información. Los datos de lectura solo se guardan localmente.

## Compilación
Con JDK 17, Gradle 8.13, SDK 36 y Python 3, ejecutar desde esta carpeta

    python3 prepare.py
    gradle --no-daemon assembleDebug

La prueba de interfaz smoke.py requiere un emulador Android desechable con adb. Activa modo avión y usa el APK de prueba instalado desde cero.

## Ediciones y atribuciones
- Texto árabe íntegro de Tanzil Project, Uthmani 1.1. Se incluye su aviso original en src/main/assets/quran-uthmani.txt. https://tanzil.net/ y https://tanzil.net/docs/text_license
- Traducción de los significados al amárico de Muhammad Sadiq y Muhammed al-Thani Habib, supervisada por Rowwad Translation Center. Publicada por QuranEnc.com, versión 1.1.2, amharic_sadiq. https://quranenc.com/am/browse/amharic_sadiq
- La copia de datos procede de https://github.com/risan/quran-json/blob/fd3da701fac8a96f29d173e3914025aa4e2b68b0/data/quranenc/amharic_sadiq.json . Su SHA-256 se valida en prepare.py. Se conservan la numeración, los textos y las notas. La validación comprueba la estructura, no la precisión lingüística.
- Antes de distribuir, revisar la edición vigente, las condiciones de https://quranenc.com/en/home/api y la interfaz con lectores nativos. Mantener créditos y metadatos, comunicar observaciones a QuranEnc y no intercalar publicidad inapropiada.
- Tipografía árabe Amiri Quran. Licencia en src/main/assets/OFL.txt.

## Comprobación manual
Buscar 2:255, pasar entre las tres vistas, ajustar el tamaño y guardar un marcador. Verificar el retorno al versículo después de reiniciar. Revisar el texto en pantallas pequeñas con ajustes del sistema ampliados. No incluye audio ni transliteración de cada versículo.

## Lectura diaria
La pestaña Today usa el calendario local. Cada ✓ cuenta una vez por versículo y fecha. El total semanal suma los siete días, incluido hoy. El historial contiene las últimas 30 referencias distintas abiertas o marcadas. En Saved, pulsar el nombre de la carpeta para reclasificar. Los avisos son opcionales, locales y aproximados. Android puede retrasarlos. La prueba automatizada usa un emulador desechable.

## Recitación
Mishary Rashid Alafasy • Quran Foundation • https://everyayah.com/data/Alafasy_128kbps/
La opción de descarga almacena archivos privados durante un máximo de seis días de uso. Se revisan al abrir, tras descargar y mediante alarma. Android puede retrasar la limpieza física. No exportar ni redistribuir. https://api-docs.quran.foundation/docs/tutorials/faq/
El reproductor Media3 requiere declarar mediaPlayback en Play antes de publicar. No incluye grabaciones en el APK.

## Fase E
Dos voces acreditadas a Quran Foundation, Alafasy y Mahmoud Khalil Al-Husary (https://everyayah.com/data/Husary_128kbps/). Los archivos se agrupan por voz y sura. El gestor permite reproducción local de los versículos disponibles, completar la sura o eliminar la descarga. La fecha es el primer vencimiento del grupo. El temporizador pausa la sesión de reproducción. La compilación de prueba utiliza R8 y reducción de recursos.

## Fase F
En la variante debug, abrir Información → Test ads → Enable para usar exclusivamente los identificadores de Google de demostración. En release, UMP controla la autorización de solicitudes con las unidades de Quran Amharic Offline. La pantalla inicial y los favoritos admiten un banner adaptable. App Open solo al volver al menú tras al menos 60 segundos, con anuncio listo. Intersticial en cambios de sección, mínimo dos cambios, 45 segundos desde arranque, 75 segundos de separación y máximo tres por actividad. El lector, la reproducción y la búsqueda no admiten anuncios.
Antes de publicar, verificar mensajes regionales y consentimiento UMP, política pública y seguridad de datos, declaración de anuncios y servicio de reproducción, firma y revisión de idiomas y de contenido. Vincular a la tienda cuando esté disponible.
