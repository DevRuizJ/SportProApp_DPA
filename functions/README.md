# Resumen IA con Google AI Studio

La callable `manageMatchChronicle` usa la Gemini API con una clave de Google AI Studio, guardada
como secreto de Firebase. La clave solo está disponible en esta Cloud Function; no se incluye
en Android ni en el repositorio. La función valida que el usuario tenga el rol `DT`, lee el
partido desde `matches/{matchId}` y guarda el borrador o la crónica aprobada en
`match_chronicles/{matchId}`.

El partido debe tener `status: "FINISHED"` y eventos activos `MATCH_START` y `MATCH_END` dentro
de su arreglo `events`.

## Configuración inicial

1. En [Google AI Studio](https://aistudio.google.com/apikey), crea una clave de Gemini API.
   Para mantener proyecto y facturación alineados, importa/selecciona el proyecto de Google Cloud
   `sportproapp-877b5` si está disponible. Si AI Studio te pide configurar facturación o verificar
   el proyecto, completa ese paso. No pegues la clave en el código ni la compartas en el chat.
2. Instala Firebase CLI y autentícate:

   ```powershell
   npm install -g firebase-tools
   firebase login
   ```

3. Desde la raíz del proyecto, guarda la clave como secreto de Functions. El comando te pedirá
   el valor en la terminal:

   ```powershell
   firebase functions:secrets:set GEMINI_API_KEY --project sportproapp-877b5
   ```

4. Instala dependencias y ejecuta las pruebas:

   ```powershell
   npm --prefix functions install
   npm --prefix functions test
   ```

5. Despliega la callable:

   ```powershell
   firebase deploy --only functions:manageMatchChronicle --project sportproapp-877b5
   ```

   Si la CLI indica que el secreto debe asociarse o crear una versión nueva, confirma el paso.
   La función está en `us-central1`. El modelo predeterminado es `gemini-4-hydrogen`; si no está
   habilitado para la clave/proyecto, cambia el valor predeterminado de `GEMINI_MODEL` en
   `src/index.ts` por un modelo disponible en AI Studio y vuelve a desplegar.

6. Agrega estas condiciones a las reglas Firestore existentes, conservando las demás reglas de
   la aplicación:

   ```text
   match /match_chronicles/{matchId} {
     allow read: if request.auth != null &&
       (resource.data.status == "APPROVED" ||
         get(/databases/$(database)/documents/users/$(request.auth.uid)).data.role == "DT");
     allow write: if false;
   }
   ```

La app consulta las crónicas aprobadas para todos los usuarios y los borradores únicamente para
el rol DT. No se incluye un archivo completo de reglas para evitar reemplazar accidentalmente las
reglas ya desplegadas.

## Probar

Inicia sesión en la app como DT y abre **Resumen IA**. Genera el resumen de un partido finalizado
con eventos de inicio y fin; el borrador debe aparecer para revisión. Apruébalo y verifica que se
publique para los demás roles. Si falla, revisa los registros de `manageMatchChronicle` en Firebase
Console y la cuota/facturación de Gemini API en AI Studio.
