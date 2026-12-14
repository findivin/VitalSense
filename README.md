# VitalSense · CHS

**VitalSense** permite monitorizarea pulsului, a saturației de oxigen (SpO₂), a temperaturii pielii și a activității. Aplicația Android **CHS** are interfață în română și poate folosi fie senzorii unui telefon compatibil, fie o placă ESP32-C3 prin Bluetooth Low Energy (BLE). Jurnalul de apă și mementourile zilnice funcționează și fără placă.

> [!IMPORTANT]
> Proiectul este experimental. Valorile sunt orientative și nu pot fi folosite pentru diagnostic. Estimarea SpO₂ de pe telefon nu este calibrată clinic. DS18B20 măsoară temperatura la suprafața pielii.

[Pornire rapidă](#pornire) · [Ghid de utilizare](#utilizare) · [Montaj și firmware](#firmware) · [Protocol BLE](#ble) · [Arhitectură și date](#arhitectura) · [Teste](#teste) · [Depanare](#depanare)

| Funcție | Sursa datelor | Ce se păstrează |
| --- | --- | --- |
| Puls și SpO₂ | Telefon compatibil sau VitalSense | Rezultatele salvate, ora și sursa, separat pentru fiecare profil |
| Temperatura pielii | VitalSense · DS18B20 | Datele sesiunii curente, în memorie |
| Activitate | VitalSense · MPU6500 | Nivelul și intensitatea mișcării în sesiunea curentă |
| Apă | Introducere manuală | Paharele, obiectivul și volumul cănii pentru fiecare profil |
| Mementouri | Program local pe telefon | Orele și starea fiecărui memento, comune tuturor profilurilor |

<a id="pornire"></a>
## Pornire rapidă

### Structura proiectului

| Director | Conținut | Cum îl deschizi |
| --- | --- | --- |
| [CHS](CHS/) | Aplicația Android, testele, schemele Room și Gradle Wrapper | Deschide folderul `CHS` în Android Studio. |
| [c3 - test](c3%20-%20test/) | Firmware-ul ESP32-C3 și decodorul pachetelor | Deschide folderul care conține `platformio.ini` în PlatformIO. |
| [hardware/enclosure](hardware/enclosure/) | Modele ale carcasei în format OpenSCAD și STL | Editează fișierele `.scad` în OpenSCAD. |

### Aplicația Android

Ai nevoie de Android Studio, Android SDK 37 și un telefon cu Android 12 sau mai nou. Aplicația declară BLE obligatoriu în [manifest](CHS/app/src/main/AndroidManifest.xml). Pentru măsurători cu telefonul am folosit **Samsung Galaxy S10, SM-G973F, Android 12**. Disponibilitatea senzorilor depinde de model și de accesul acordat de sistem.

1. Deschide `CHS` în Android Studio și lasă Gradle să sincronizeze proiectul.
2. Selectează un telefon conectat prin USB, cu depanarea USB activă și autorizată.
3. Rulează modulul `app`. La prima pornire poți parcurge ghidul sau apăsa **Sari peste**.
4. Pentru o probă fără senzori, alege un profil demonstrativ și deschide **Puls** sau **Oxigen (SpO₂)**.

Pentru compilare din PowerShell, pornește din rădăcina depozitului. Adaugă `adb` în `PATH` și configurează `JAVA_HOME` pentru JDK-ul folosit de Android Studio.

```powershell
Set-Location .\CHS
.\gradlew.bat assembleDebug
adb devices
adb install -r .\app\build\outputs\apk\debug\app-debug.apk
adb shell am start -n com.example.chs/.MainActivity
```

Pe Linux sau macOS folosește `./gradlew assembleDebug` din `CHS/`. APK-ul se generează în `app/build/outputs/apk/debug/app-debug.apk`. Pentru o actualizare peste aplicația instalată, păstrează același identificator și aceeași cheie de semnare. Dezinstalarea șterge datele locale.

<a id="utilizare"></a>
## Ghid de utilizare

**Acasă** afișează profilul activ, starea dispozitivului și ultimele valori. **Live** arată datele transmise de placă. În **Setări** poți gestiona profilul, mementourile, tema, conexiunea și ghidul introductiv.

### Profiluri și istoric

La prima instalare se creează un profil personal și cinci profiluri demonstrative cu un an de date simulate pentru puls și SpO₂. Poți adăuga profiluri cu nume, vârstă opțională între 1 și 120 de ani și descriere. Aplicația reține profilul selectat între porniri. Verifică numele înainte de a salva o valoare, inclusiv după deschiderea unei notificări.

1. Din **Acasă**, deschide **Puls** sau **Oxigen (SpO₂)** și apasă **+ Măsoară**.
2. Alege **Senzorul telefonului** sau **Dispozitivul VitalSense**. Pentru placă, conectează mai întâi dispozitivul.
3. Așază degetul pe senzor și urmărește mesajele de pe ecran. La final alege **Salvează** sau **Repetă**.

Istoricul afișează media și numărul măsurătorilor din perioada selectată, graficul și cele mai recente cinci valori ale profilului. Filele **Zile**, **Săptămâni** și **Luni** grupează valorile pe 7 zile, 8 săptămâni sau 12 luni. Săptămâna începe luni. Săgețile schimbă perioada.

### Jurnalul de apă

Deschide **Acasă → Apă**. Fiecare apăsare pe **+ 250 ml** adaugă un pahar și actualizează totalul, bara de progres și graficul. Valorile inițiale sunt **250 ml** pentru o cană și **2.000 ml** pentru obiectivul zilnic. Le poți modifica din meniul **⋮**. Paharele deja salvate își păstrează volumul.

- Folosește săgețile sau atinge data pentru a selecta o zi din trecut. Ora afișată este ora locală la care ai introdus paharul.
- Pentru a corecta o greșeală, apasă coșul de lângă înregistrare și confirmă ștergerea.
- Atinge graficul pentru ultimele 7 zile sau pictograma de istoric. Poți compara 7 zile, 8 săptămâni sau cele 12 luni ale unui an și poți inspecta fiecare bară.
- **Partajare** deschide meniul Android cu data, totalul și obiectivul zilei selectate.

Media zilnică include numai zilele cu înregistrări. De exemplu, 750 ml luni și 500 ml joi dau o medie de **625 ml/zi**, chiar dacă celelalte cinci zile sunt goale.

### Mementouri zilnice

În **Setări → Notificări → Mementouri zilnice**, apasă **+ Adaugă** lângă **Puls** sau **Oxigen (SpO₂)**. Introdu ora în format de 24 de ore sau folosește cadranul și apasă **Salvează**.

- Poți alege mai multe ore pentru fiecare parametru. Comutatorul suspendă o singură oră. Atinge ora pentru a o modifica sau șterge.
- Programul pornește gol și este comun tuturor profilurilor de pe telefon. Jurnalul de apă nu trimite mementouri.
- Atingerea notificării deschide alegerea sursei de măsurare. Senzorii pornesc numai după alegerea sursei.
- Aplicația reprogramează orele după repornire, actualizare sau schimbarea ceasului ori a fusului orar. Dacă alarmele exacte sunt indisponibile, Android poate întârzia notificarea.

### Conectarea prin Bluetooth

Pornește placa și Bluetooth pe telefon. Apasă cardul **VitalSense** din **Acasă** sau deschide **Setări → Dispozitiv → Gestionează conexiunea**. Acordă permisiunile, apasă **Caută dispozitive** și alege **Conectează** lângă **VitalSense**.

În **Live**, poți urmări pulsul, SpO₂, temperatura pielii și activitatea. Cardul de temperatură arată minimul, maximul, media și tendința. Cardul de activitate arată timpul petrecut în **Repaus**, **Ușor** și **Activ**, proporția timpului în mișcare și intensitatea RMS.

La pierderea legăturii, aplicația încearcă reconectarea cu pauze de la 2 la 30 de secunde. Adresa plăcii rămâne în memoria procesului. După o pornire nouă poate fi necesară o nouă scanare.

<a id="firmware"></a>
## Montaj și firmware ESP32-C3

Firmware-ul **1.3** folosește Arduino și PlatformIO. Pinii sunt definiți în [config.h](c3%20-%20test/src/config.h). Cele două module I²C folosesc magistrale diferite.

| Componentă | Rol | Interfață | Pini ESP32-C3 SuperMini |
| --- | --- | --- | --- |
| MAX30102 | Semnal optic roșu și infraroșu pentru puls și SpO₂ | I²C hardware | SDA GPIO 6, SCL GPIO 8 |
| MPU6500 | Mișcare și nivel de activitate | I²C software, adresa `0x68` | SDA GPIO 4, SCL GPIO 5 |
| DS18B20 | Temperatura pielii | 1-Wire | Date GPIO 10 |

Verifică varianta plăcii înainte de montaj. În configurația proiectului, GPIO 8 este folosit și de LED-ul plăcii și influențează pornirea. Tabelul descrie liniile de semnal. Pentru alimentare și rezistențele de polarizare, consultă documentația modulelor pe care le folosești.

[platformio.ini](c3%20-%20test/platformio.ini) selectează mediul `esp32-c3-devkitm-1` și bibliotecile OneWire, DallasTemperature și SparkFun MAX3010x. Din rădăcina depozitului, cu PlatformIO CLI instalat, compilează înainte de a încărca firmware-ul pe placă.

```powershell
Set-Location '.\c3 - test'
pio run
pio run --target upload
pio device monitor --baud 115200
```

La pornire, monitorul serial afișează starea fiecărui senzor. Serviciul BLE poate porni chiar dacă un senzor lipsește. Firmware-ul reîncearcă inițializarea senzorilor indisponibili la 5 secunde. Pentru testarea semnalului optic există opțiunea `DEBUG_PPG` în `config.h`.

<a id="ble"></a>
## Protocol BLE

Placa **VitalSense** calculează valorile și transmite un pachet pe secundă. Definiția din [ble_protocol.h](c3%20-%20test/src/ble_protocol.h) și parserul Android din [VitalsPacket.kt](CHS/app/src/main/java/com/example/chs/ble/VitalsPacket.kt) trebuie actualizate împreună când se schimbă formatul.

| Element | UUID | Utilizare |
| --- | --- | --- |
| Serviciu | `77640001-6f68-4405-8f91-f3ae0157a34c` | Identificarea dispozitivului |
| Live | `77640002-6f68-4405-8f91-f3ae0157a34c` | READ și NOTIFY |
| Info | `77640003-6f68-4405-8f91-f3ae0157a34c` | READ |

<details>
<summary>Structura pachetului Live și exemplu de decodare</summary>

Protocolul **v1** folosește **20 de octeți**, în ordine little-endian. Parserul respinge pachetele cu altă lungime sau versiune. Un indicator de validitate dezactivat înseamnă că valoarea respectivă lipsește, chiar dacă în câmp apare zero.

| Poziție | Tip | Conținut |
| --- | --- | --- |
| 0 | uint8 | Versiunea protocolului, `1` |
| 1 | uint8 | Biții 0–7, în ordine, indică senzor de puls funcțional, deget prezent, puls valid, SpO₂ valid, senzor termic funcțional, temperatură validă, temperatură stabilă, senzor de mișcare funcțional |
| 2 | uint8 | Biții 0–2 indică semnal instabil, saturație a semnalului și calibrarea senzorului de mișcare |
| 3 | uint8 | Activitate, `0` repaus, `1` ușoară, `2` activă |
| 4–5 | uint16 | Puls în bpm × 10 |
| 6–7 | uint16 | SpO₂ în % × 10 |
| 8–9 | int16 | Temperatura pielii în °C × 100 |
| 10–11 | uint16 | Indice de perfuzie în % × 100 |
| 12–13 | uint16 | Accelerație RMS în g × 1.000 |
| 14–15 | uint16 | Număr de secvență pentru urmărirea pachetelor pierdute |
| 16–19 | uint32 | Secunde de la pornirea plăcii |

Din folderul `c3 - test`, verifică pachetul de exemplu cu [decodorul Python](c3%20-%20test/tools/decode_packet.py).

```powershell
py -3 tools/decode_packet.py 01-FF-04-00-AE-02-D6-03-8F-0C-23-00-0E-00-05-00-3C-00-00-00
```

Rezultatul așteptat este 68,6 bpm, SpO₂ 98,2%, temperatura 32,15 °C, activitate în repaus și secvența 5.

</details>

### Cum se obține rezultatul

**VitalSense.** Aplicația acceptă valori marcate ca valide de firmware, cu degetul pe senzor și semnal stabil, fără saturație. Filtrul Android acceptă 30–220 bpm și 70–100% SpO₂. Rezultatul este mediana a 10 valori valide. Sesiunea expiră dacă cele 10 valori nu sunt disponibile în 60 de pachete. Vezi [DeviceMeasurement.kt](CHS/app/src/main/java/com/example/chs/domain/DeviceMeasurement.kt).

**Puls pe telefon.** Aplicația folosește `Sensor.TYPE_HEART_RATE` și ignoră evenimentele nesigure sau în afara intervalului 30–220 bpm. Pentru rezultat sunt necesare 10 secunde de semnal valid.

**SpO₂ pe telefon.** Pe Galaxy S10, aplicația citește canalele `com.samsung.sensor.hrm_led_ir` și `com.samsung.sensor.hrm_led_red` ale senzorului MAX86915. [Spo2Calculator.kt](CHS/app/src/main/java/com/example/chs/domain/Spo2Calculator.kt) păstrează o fereastră de 8 secunde și aliniază eșantioanele roșii la momentele celor infraroșii. DC este media semnalului, iar AC este valoarea RMS după eliminarea mediei mobile pe o secundă.

```text
R = (AC_red / DC_red) / (AC_ir / DC_ir)
SpO₂ estimat = 110 − 25 × R, limitat la intervalul 70–100%
```

Se ignoră valorile zero și prima secundă de stabilizare. Estimarea cere minimum 4 secunde de date la cel puțin 20 Hz, perfuzie între 0,05% și 20%, corelație de minimum 0,6 și salturi de cel mult 5% între eșantioane consecutive. Rezultatul folosește mediana estimărilor valide pe 15 secunde. Aceste praguri descriu algoritmul aplicației.

<a id="arhitectura"></a>
## Arhitectură și date

Aplicația folosește Kotlin, Jetpack Compose, Material 3, Navigation Compose și MVVM. [AppContainer](CHS/app/src/main/java/com/example/chs/di/AppContainer.kt) construiește dependențele. [AppNavHost](CHS/app/src/main/java/com/example/chs/ui/navigation/AppNavHost.kt) definește rutele. Ecranele observă starea expusă de ViewModel prin Flow.

```mermaid
flowchart LR
    Phone["Senzori telefon"] --> Measure["Sesiune de măsurare"]
    ESP["ESP32-C3"] --> BLE["VitalSenseRepository"]
    BLE --> Measure
    BLE --> Live["Live · ultimele 600 de pachete"]
    Measure -->|Salvează| DB[("Room · pulse.db")]
    Water["Jurnal de apă"] --> DB
    DB --> History["Profiluri, istoric și grafice"]
    Settings["Setări"] --> Prefs[("DataStore")]
    Prefs --> Alarm["AlarmManager"]
    Alarm --> Notification["Notificare"]
    Notification --> Source["Alegerea sursei"]
```

Versiunile sunt în [catalogul Gradle](CHS/gradle/libs.versions.toml), [configurația modulului](CHS/app/build.gradle.kts) și [Gradle Wrapper](CHS/gradle/wrapper/gradle-wrapper.properties). Configurația curentă folosește Gradle 9.6.0, AGP 9.4.0, Kotlin 2.2.10, KSP 2.3.10 și Room 2.8.5, cu `minSdk 31` și `compileSdk` / `targetSdk 37`.

### Stocare locală

| Componentă | Date |
| --- | --- |
| `profiles` | Nume, vârstă, descriere și marcaj pentru date demonstrative |
| `measurements` | Profil, parametru, valoare, moment și sursă (`PHONE` sau `DEVICE`) |
| `water_entries` | Profil, zi locală, minut și volum în ml |
| `water_settings` | Obiectiv zilnic și volum al cănii pentru fiecare profil |
| DataStore `user_prefs` | Profil selectat, ghid introductiv, temă și programele de notificări |

[Schemele Room](CHS/app/schemas/) sunt versionate. Migrarea **4 → 5** reunește vechile tabele de puls și oxigen în `measurements`. Migrarea automată **5 → 6** adaugă tabelele pentru apă. Versiunile de dezvoltare 1–3 sunt recreate la actualizare.

Ultimele 600 de pachete BLE rămân în memorie, aproximativ 10 minute la ritmul nominal. Temperatura și activitatea nu au istoric permanent. Aplicația nu cere cont și nu sincronizează datele cu un server. Înainte de a partaja rezumatul de apă, verifică destinația în meniul Android.

### Permisiuni Android

| Permisiune | Utilizare |
| --- | --- |
| `BODY_SENSORS` | Acces la senzorii telefonului pentru puls și SpO₂ |
| `BLUETOOTH_SCAN`, `BLUETOOTH_CONNECT` | Descoperirea și conectarea plăcii. Scanarea declară `neverForLocation`. |
| `POST_NOTIFICATIONS` | Afișarea mementourilor. Pe Android 13+ aplicația cere acordul la activarea unui memento. |
| `SCHEDULE_EXACT_ALARM` | Programarea la ora aleasă, dacă telefonul permite accesul special |
| `RECEIVE_BOOT_COMPLETED` | Refacerea programului după repornire |

<a id="teste"></a>
## Teste și verificări

Din folderul `CHS`, rulează verificările locale fără telefon.

```powershell
.\gradlew.bat testDebugUnitTest lintDebug assembleDebug assembleDebugAndroidTest
```

- [Testele unitare](CHS/app/src/test/) acoperă semnalul PPG, alegerea senzorilor, pachetele BLE, sesiunile de măsurare, statisticile, jurnalul de apă și programarea notificărilor. Testele pentru mementouri includ miezul nopții, trecerea dintre ani și schimbarea orei.
- [Înregistrarea S10 fără deget pe senzor](CHS/app/src/test/resources/ppg/s10_no_finger.csv) verifică faptul că un semnal fără contact nu produce o estimare SpO₂.
- [Testele instrumentate](CHS/app/src/androidTest/) verifică navigarea, interfața, baza de date Room și migrările. Testul `PpgSensorProbeTest` folosește senzorii fizici.
- Rapoartele HTML sunt în `app/build/reports/tests/testDebugUnitTest/index.html` și `app/build/reports/lint-results-debug.html`.

> [!WARNING]
> Pe un telefon cu date pe care vrei să le păstrezi, evită `connectedAndroidTest`. Procesul poate dezinstala aplicația după teste. Folosește un dispozitiv de test sau instalează APK-urile cu `-r` și rulează explicit clasele dorite.

```powershell
adb install -r .\app\build\outputs\apk\debug\app-debug.apk
adb install -r -t .\app\build\outputs\apk\androidTest\debug\app-debug-androidTest.apk
adb shell am instrument -w -e class com.example.chs.data.AppDatabaseTest com.example.chs.test/androidx.test.runner.AndroidJUnitRunner
adb shell am instrument -w -e class com.example.chs.NavigationTest com.example.chs.test/androidx.test.runner.AndroidJUnitRunner
```

<details>
<summary>Probă opțională pentru senzorul optic al telefonului</summary>

Pe un dispozitiv compatibil, după acordarea permisiunii pentru senzori, următoarele comenzi înregistrează 30 de secunde de semnal și afișează calea fișierului CSV în jurnal. Păstrează înregistrările personale în afara depozitului.

```powershell
adb shell am instrument -w -e class com.example.chs.PpgSensorProbeTest -e probeSeconds 30 -e probeFile finger.csv com.example.chs.test/androidx.test.runner.AndroidJUnitRunner
adb logcat -d -s PpgProbe:I
```

</details>

<a id="depanare"></a>
## Depanare

| Simptom | Ce poți verifica |
| --- | --- |
| Android Studio nu găsește modulul `app` | Deschide directorul `CHS` care conține `settings.gradle.kts`. Verifică SDK 37 și sincronizarea Gradle. |
| `adb devices` afișează `offline` sau `unauthorized` | Deblochează telefonul, reconectează cablul și confirmă solicitarea de depanare USB. |
| Senzorul telefonului lipsește | Verifică permisiunea pentru senzori și lista **Senzori detectați** din măsurarea SpO₂. Pentru estimare sunt necesare ambele canale optice. |
| Măsurarea se reia sau expiră | Ține degetul nemișcat, fără presiune excesivă. Pierderea contactului întrerupe progresul pe telefon. După revenirea din fundal, reia măsurarea. |
| Placa nu apare în listă | Verifică alimentarea, Bluetooth, permisiunile și numele `VitalSense`. Pornește o nouă căutare după încheierea scanării. |
| Placa este conectată, dar o valoare lipsește | Verifică starea senzorului la 115200 baud, indicatorii de validitate și versiunea protocolului. |
| Notificarea lipsește sau întârzie | Verifică ora locală, comutatorul mementoului, canalul **Mementouri pentru măsurători** și accesul **Alarme și mementouri** din Android. |
| Graficul de apă pare incomplet | Verifică profilul și data selectată. Zilele fără pahare nu intră în medie. |
