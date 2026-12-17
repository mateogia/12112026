# Importante: Evidencias y defensa al final del archivo

# Robot Operations Monitor — Base del examen final DAI

Proyecto adaptado de **Jornadas** (`android.zip`) con el mismo Gradle Wrapper, AGP, Kotlin, compilador Compose, SDK y conjunto de dependencias. Se reemplazó el caso de jornadas por supervisión de robots y se cambió el identificador de aplicación para no sobrescribir Jornadas en el dispositivo. Se configuró Release con minificación para mantener la concordancia con la defensa escrita.

## Abrir y ejecutar

1. Descomprimir en una carpeta nueva y abrir esta carpeta (`RobotOperationsMonitor`) en Android Studio.
2. Seleccionar JDK 17 en Gradle JDK. Android SDK 34 debe estar instalado.
3. Sincronizar Gradle y ejecutar `app` en el emulador/dispositivo. El Wrapper ya está incluido; no ejecutar scripts de instalación ni actualizar versiones.


| Componente | Versión conservada de Jornadas |
|---|---|
| Gradle | 8.7 |
| AGP | 8.5.2 |
| Kotlin y kapt | 1.9.24 |
| Compose Compiler | 1.5.14 |
| Compose BOM | 2024.06.00 |
| Lifecycle | 2.8.3 |
| Room | 2.6.1 |
| Retrofit y converter-gson | 2.11.0 |
| compileSdk / targetSdk | 34 / 34 |
| minSdk / JDK | 26 / 17 |

No se agregaron dependencias directas nuevas. OkHttp y Gson se utilizan a través de las dependencias transitivas ya presentes en Jornadas. Para el ViewModel se puede usar `by viewModels()` de Activity, como en el proyecto anterior.

## Fuentes de datos

- **Flota y operaciones:** cliente Retrofit con interceptor OkHttp local. `GET /robots` y `POST /robots/{id}/operations` producen JSON y errores reproducibles. La URL `https://robot-exam.invalid/` es nominal; nunca se abre una conexión real. No hay servidor ni robot físico. El archivo `mock_config.json` selecciona los escenarios para las próximas llamadas.
- **Directorio ficticio de operadores:** `GET https://jsonplaceholder.typicode.com/users/1`, consulta pública por HTTPS (443), sin token. Muestra nombre y usuario. No se envían datos de flota ni credenciales. El cliente público es independiente del interceptor local y tiene un timeout total configurado de 8 segundos. No es autenticación ni autorización.
- **GET alternativo local:** mismo contrato `OperatorApi`, respuesta local controlada a `/users/1`. Permite probar el caso sin Internet. El origen se muestra explícitamente al obtener una respuesta; no hay fallback automático que oculte un error real. Los contadores GET/POST de flota no incluyen las consultas de directorio.

El GET público es complementario; las cuatro consignas se pueden resolver íntegramente sin conexión después del build. Si la red del aula falla, configurar `operatorSource` en `MOCK`. Las dependencias deben estar cacheadas por separado de la conectividad en ejecución.

## Código inicial

`MainActivity.kt` concentra el estado y las consultas: esta deficiencia es deliberada. `local/RobotDatabase.kt` contiene la Entity, DAO y Database sin integración. `remote/` contiene interfaces y clientes Retrofit. `mock/` proporciona los escenarios de laboratorio, que no deben alterarse para simular resultados correctos. No existe panel de escenarios: se configura por JSON. La tarea se describe en `CONSIGNA.md`.

El estado crítico, el filtrado, la persistencia, el aislamiento de capas y las reglas de operación son trabajo del estudiante. No se proporciona una solución.

## Configurar el mock sin interfaz de pruebas

El archivo por defecto es `app/src/main/assets/mock_config.json`. Para cambiarlo en el código, editarlo y volver a ejecutar la app. No se requiere cambiar Kotlin ni Gradle. El mock lee la configuración en cada consulta; la copia privada `files/mock_config.json`, si existe, tiene prioridad sobre el asset. Esto permite modificar un escenario sin recompilar, reiniciar, rotar ni borrar Room.

```json
{
  "fetchMode": "NORMAL",
  "operationMode": "ACCEPTED",
  "operatorSource": "PUBLIC"
}
```

`fetchMode`: NORMAL, LOW_BATTERY, RECOVERED, THRESHOLD, WORKING, EMPTY, HTTP_ERROR, TIMEOUT, STALE o CUSTOM. `operationMode`: ACCEPTED, REJECTED, TIMEOUT. `operatorSource`: PUBLIC o MOCK. Los valores son sensibles a mayúsculas. En CUSTOM, `robots` es una lista de objetos con `id`, `name`, `sector`, `battery`, `status`, `ageSeconds`; ver `escenarios/custom.json`. `ageSeconds` es relativo al momento de la consulta, no un timestamp absoluto. Los datos inválidos producen un error, nunca se reemplazan silenciosamente por el escenario normal. Los presets conservan las flotas de los exámenes.

## Evidencias

**1. Error 503 con datos guardados** (`http_error.json`)
Se cerró y se reabrió la app con el servidor fallando. La flota se recupera de Room y se informa el error.
[<img width="1080" height="2400" alt="Screenshot_20261217_193119" src="https://github.com/user-attachments/assets/e9ec2f5e-918b-4c62-93c4-858a0ddc7bf4" />
]

**2. Flota vacía confirmada** (`empty.json`)
La consulta fue exitosa y devolvió una lista vacía, por lo que reemplaza a la flota anterior.
[<img width="1080" height="2400" alt="Screenshot_20261217_193257" src="https://github.com/user-attachments/assets/2d371d08-4122-4c66-beb0-a7ab4fe6c811" />
]

**3. Solicitud sin respuesta** (`operation_timeout.json`)
El resultado se muestra como desconocido, no como rechazado, y no se reenvía automáticamente.
[<img width="1080" height="2400" alt="Screenshot_20261217_193452" src="https://github.com/user-attachments/assets/7357c4b2-cfb1-4fee-90bd-b0fbb2ca999f" />
]

**4. Solicitud rechazada** (`operation_rejected.json`)
El gateway respondió explícitamente que no acepta la solicitud.
[<img width="1080" height="2400" alt="Screenshot_20261217_193612" src="https://github.com/user-attachments/assets/179e27e4-05d9-4bed-9cf2-3da7df9e51c5" />
]

## Defensa

### 1. Arquitectura
- **Antes:** `RobotScreen` llamaba a Retrofit directamente y guardaba todo en `remember`. Al rotar se perdían la búsqueda y el resultado, y se repetía el GET, porque Android destruye y recrea la Activity.
- **Ahora:** la pantalla muestra un `StateFlow` y avisa acciones; el ViewModel mantiene el estado y los Repository acceden a los datos.
- **Mejora:** el ViewModel sobrevive a la rotación, así que no se pierde el estado ni se repite la consulta.

### 2. Persistencia y fallos
- **Antes:** ante un error, el `catch` vaciaba la lista y mostraba "Sin robots". Una falla de red parecía una flota vacía. Room existía, pero no se usaba.
- **Ahora:** el Repository observa Room y el ViewModel le pasa el estado a la pantalla. Un GET exitoso reemplaza toda la flota en una `@Transaction`; un error no modifica lo guardado.
- **Mejora:** el supervisor conserva la última información válida, incluso al reabrir sin servidor, y sabe que la consulta falló. La tabla `sincronizacion` distingue una flota vacía confirmada de no haber recibido datos nunca.

### 3. Filtro de críticos
- **Antes:** solo se podía buscar por nombre o ID; había que revisar robot por robot para encontrar los críticos.
- **Ahora:** el ViewModel combina la flota de Room con el filtro elegido (ERROR **o** batería menor al 20%).
- **Mejora:** la lista se actualiza si cambia el filtro o la flota, y la selección se conserva al rotar.

### 4. Solicitudes
- **Antes:** el botón estaba siempre habilitado y permitía duplicados. Una solicitud aceptada decía "Operación completada" y un timeout decía "Solicitud rechazada": la app afirmaba cosas que no podía saber.
- **Ahora:** `motivoBloqueo()` aplica las reglas en el botón y otra vez en el Repository, antes de enviar. El ViewModel frena los duplicados.
- **Mejora:** la app solo afirma lo que sabe: en curso, aceptada (sin asegurar que se ejecutó), rechazada o desconocida.

**Limitación:** las solicitudes están solo en memoria. Si muere el proceso se pierden y no se reenvían; la consigna no exige persistirlas.
