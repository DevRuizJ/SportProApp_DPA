# SportProApp_DPA
Proyecto desarrollo móvil.

## Activar las funciones conectadas a Firebase

La app usa la base Firestore `sportpro-live`. Comunidad guarda una foto JPEG de hasta 220 KiB por publicación en un documento privado de Firestore. El resumen se genera para partidos finalizados y solo se publica después de que su responsable revise el borrador. El proveedor recibe marcador, minuto, tipo de evento y lado del equipo.

1. Ejecuta las pruebas de reglas en un proyecto local de demostración.

   ```bash
   npm --prefix tools/firebase-tests ci
   firebase emulators:exec --only firestore --project demo-sportpro --config firebase.tests.json "npm --prefix tools/firebase-tests test"
   ```

2. El administrador de Firebase debe habilitar Cloud Functions en el proyecto de destino y configurar la clave de OpenAI en Secret Manager. Con la sesión de Firebase CLI del administrador, valida el ID explícito del proyecto antes de desplegar.

   ```bash
   npm --prefix functions install
   npm --prefix functions test
   firebase functions:secrets:set SPORTPRO_OPENAI_API_KEY --project ID_DEL_PROYECTO
   firebase deploy --only firestore:rules,functions --project ID_DEL_PROYECTO
   ```

3. En Android, el usuario puede pulsar **Activar notificaciones** en su panel y conceder el permiso del dispositivo. Prueba un anuncio y una convocatoria desde cuentas distintas en el proyecto de pruebas.
