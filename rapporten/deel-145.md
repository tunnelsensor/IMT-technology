# Hoofdstuk 145: de security core met 20 MB eigen opslag, de rest op SSD's

## Korte samenvatting

- Gebouwd: de kern heeft 20 MB eigen opslag (config `coreStorageMb`), ook zonder SSD.
- Gebouwd: een SSD die uit een rack met stroom gehaald wordt, neemt de diagrammen mee die daarna niet meer passen.
- Gebouwd: een SSD met diagrammen geeft ze aan de kern van het rack waarin je hem steekt (ook een ander datacenter).
- Gebouwd: een meegenomen (gemijnde) kern houdt alleen de diagrammen die in zijn eigen 20 MB passen.
- Open: de beschermde zone verdwijnt niet bij het meenemen van een kern; waypoints van brillen zijn niet aangepast.
- Versie: niet verhoogd (blijft 2.34, om niet te botsen met andere sessies). Branch `feature/storage-145`, drie commits, niet gepusht naar master.
- Tests: 759 automatische tests slagen, inclusief de nieuwe `datacenter_ssd_takes_programs_along` en een controle op de 20 MB in `datacenter_ram_and_ssd_feed_the_processors`.

## Uitleg

### Wat de wens was

"Er mag niks onthouden worden op een security core, alles wordt op een SSD bewaard." Het antwoord was: de core heeft 20 MB eigen opslag zodat je al een beetje kunt programmeren zonder datacenter, en al de rest staat op SSD's. Haal je een SSD eruit, dan verdwijnt dat deel; zet je hem in een ander datacenter, dan krijgt die persoon de data; een gestolen core geeft alleen wat op de core zelf staat.

### Hoe het werkt

**1. Eigen opslag.** `ImtConfig.Logic.CORE_STORAGE_MB` (standaard 20) wordt in `LogicStats.blockCapacity` opgeteld bij de SSD's. `LogicServer.Stats.storageMb()` is kern plus SSD's. Dat getal gebruiken de melding "Not enough storage" (in `SecurityOs` en `SdDesktop`), de Monitor-tegel en `Datacenter.ssdUsedMb`. Zonder SSD kun je dus al diagrammen opslaan. Draaien vraagt nog steeds een CPU, RAM en een SSD.

**2. SSD eruit.** De container van een rack (`ServerRackBlockEntity`) meldt via `removeItem` en `removeItemNoUpdate` dat er een onderdeel uit gaat. Is het een SSD en draait het rack mee (status ONLINE), dan berekent `ssdTaken` de opslag die overblijft. Programma's die daarna niet meer passen gaan, van onderen af, in de nieuwe data component `ssd_data` op de SSD en verdwijnen uit de kern. Het logboek van de kern meldt het. De component wordt alleen bewaard en niet naar spelers gestuurd, omdat hij groot kan worden.

**3. SSD erin.** Elke twee seconden (`update`) kijkt een rack met stroom of er een SSD met `ssd_data` in zit (`absorbSsdData`). De programma's komen in de kern, uitgeschakeld, zolang ze passen. Heet er al een programma zo, dan krijgt het een nummer erachter. Wat niet past blijft op de SSD.

**4. Gestolen kern.** In `SecurityCoreBlockEntity.pack` (wat bij het mijnen op de item komt) worden alleen de programma's bewaard die in `blockCapacity(0)` passen, van boven naar beneden. Eigenaar, instellingen en keycards blijven zoals ze waren.

### Keuzes

- Er verdwijnt niets bij een rack zonder stroom of zonder netwerk: een stroomstoring mag nooit data wissen. Alleen echt uitnemen telt.
- De data gaat met de SSD mee in plaats van weg te vallen, zodat "de SSD stelen" ook echt data oplevert.
- De diagrammen komen uit in een nieuw datacenter, zodat ze niet ongevraagd gaan draaien.
- Bij de test wordt alles in één tik gedaan, omdat de configwaarden tijdelijk worden aangepast en andere tests in dezelfde groep ze anders zouden zien.

### Bestanden

`config/ImtConfig.java`, `logic/LogicStats.java`, `logic/LogicServer.java`, `logic/Datacenter.java`, `logic/ServerRackBlockEntity.java`, `registry/ModDataComponents.java`, `security/SecurityCoreBlockEntity.java`, `security/os/SecurityOs.java`, `sdcard/SdDesktop.java`, `client/os/MonitorApp.java`, `gametest/DatacenterGameTests.java`, `PLAN.md`.

### Wat nog open staat

- De beschermde zone van een meegenomen kern blijft bestaan; volgens het plan zou ze moeten verdwijnen.
- Waypoints van brillen staan al op de SSD's van het datacenter en gaan nog niet met een SSD mee.
- Een kern die jij zelf mijnt verliest ook de diagrammen buiten zijn 20 MB. Dat volgt uit het plan, maar kan verrassen.
- De versie is niet verhoogd en het testaantal in PLAN.md is niet bijgewerkt.
- Er is geen aparte test voor de gestolen kern.
