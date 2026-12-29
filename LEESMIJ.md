# I.M.T Technology — de I.M.T-bril voor Minecraft 1.21.1

Een mod die je een I.M.T-bril geeft (**I.M.T** = "I Am Tunnelsensor"): een HUD, drones, een
satelliet, schilden, illusies, redstone op afstand, en zelfs muziek. De gebouwen in je wereld
(de toren, de bunker en de satelliet) zijn van **DLA**. Alles werkt met
**Minecraft 1.21.1** en **NeoForge 21.1.251** (of nieuwer).

---

## 1. Installeren

1. Bouw de mod: `gradlew build`
   De jar komt in `build/libs/`, met de versie in de naam (bijvoorbeeld `imttech-1.2.0.jar`). Het laatste
   getal telt vanzelf mee: elke commit maakt het één hoger (zie `mod_version` in `gradle.properties`).
   Het middelste getal gaat omhoog als er iets nieuws bij komt (een nieuw blok, item of systeem), het eerste
   bij een grote update (dan wordt het bijvoorbeeld 2.0.0).
2. Zet die jar in de map `mods` van je Minecraft-installatie (met NeoForge 21.1.251 of nieuwer voor 1.21.1).
3. Wil je alleen even testen zonder te installeren? Gebruik `gradlew runClient`.

**Had je de mod al toen hij nog Stark Tech heette** (`starktech-2.0.0.jar`)? Haal die oude jar
dan uit je `mods`-map, anders draaien ze allebei. Je spraakmodellen, AI-geheugen, Claude-sleutel,
Spotify-koppeling, spraakcommando's en instellingen verhuizen bij de eerste start vanzelf mee
(de map `starktech` wordt `imttech`). Oude werelden niet: blokken en items van de mod verdwijnen
daaruit, want ze heetten nog `starktech:...`.

Alles testen dat op de server gebeurt: `gradlew runGameTestServer` (445 automatische tests).

---

## 2. Beginnen in het spel

- **Hoe werkt een item?** Houd in je inventaris (of een kist, het creative-menu, JEI) je muis op een item
  en houd **W** ingedrukt: dan gaat **How it works** open, een animatie zoals Ponder van Create (zie "How
  it works" in hoofdstuk 5). Het knopje **?** rechtsboven in je inventaris toont alle onderwerpen.
- **In het creative-menu** staat alles van I.M.T op tien tabbladen, achter Combat: **Resources** (chips, upgrades,
  materialen), **Equipment** (de bril, het harnas, het raketpakket, de drone, de Illusion Jammer, en de holster, de
  pouches, de rugzakken en de MOLLE-pouches, het vest en de plates), **Weapons** (de geweren met hun magazijnen en munitie, de granaten, de
  ladingen en de banken), **Gun Parts** (de onderdelen van alle geweren en de Gun Sling), **Attachments**, **Power**,
  **Interior**, **Security**, **Robots** en **Datacenter**.
- **De bril kun je niet maken.** Er bestaat geen recept voor: de enige I.M.T-bril in je
  wereld ligt in de kluis van een DLA Tower. Zoek er dus eerst een (zie hieronder).
- Craft een **computerchip** (koper, goud, redstone, diamant) — die heb je nodig voor bijna al het
  andere: het laadstation, de relais, de laserzenders en de upgrades.
- Zet de bril op je hoofd (helm-slot). De eerste die hem opzet is de eigenaar; anderen krijgen
  "toegang geweigerd".
- Craft het **laadstation** om de bril op te laden. Het laadt alleen uit het net (sinds 6 november
  gaat er geen redstone meer in): zet een **zonnepaneel** of een **warmtegenerator** neer en verbind
  die met **stroomkabels** (zie "Stroom en kabels"). Upgrades (batterij, scanner, drones) bouw je in
  aan de **harnas-werkbank**: de bril is daar het vierde stuk op het hologram (zie "Het harnas").
- **Batterij leeg = de bril is uit** (sinds 12 november). Loopt hij leeg terwijl je hem draagt, dan zegt I.M.T eerst
  één laatste zin (de HUD staat dan nog, rood); is die gedaan, dan flikkert de HUD uit ("BATTERY DEPLETED") met een
  zacht uitschakelgeluid. Daarna zie je
  niets meer van de bril, zegt ze niets meer (ook geen meldingen over je basis of je drones), en doen **G** en
  alle andere toetsen van de bril niets. Een verkenningsdrone of spionagebeeld waar je doorkeek, stopt. Laad hem op
  in het laadstation; krijgt hij weer stroom terwijl je hem draagt, dan start hij opnieuw op.
- Zoek een **DLA Tower** in je wereld: een wolkenkrabber van 41 x 110 blokken met een
  verlicht DLA-logo en een blauwe lichtstraal uit de kroon (die zie je van ver). Binnen: een
  lobby met receptie, een lab, een archief, een hangar, een woonverdieping, de beveiliging,
  een penthouse en een landingsdek op het dak. Naar boven ga je met de glazen liftkoker
  (een ladder) in de lobby. In de gewone kisten vind je materiaal en upgrades — maar
  **geen bril**. De bril ligt in de **kluis** bovenin, en die geeft zich niet zomaar gewonnen:
  eerst door de lasergang (rayshields waar je niet doorheen komt), dan de omweg via drie
  deuren met verstopte schakelaars, en in de kluis zelf staan vier beveiligingstorentjes.
  (De lasers draaien op stroom. Wie goed kijkt, vindt misschien een andere manier...)
  En kijk uit voor de drukplaat voor de kluiskist: stap je erop, dan schieten er vier
  laserzuilen uit de vloer omhoog en sta je in een kooi.
  **Hoe vaak en waar** (12 december): elk gebouw (de toren, de DLA-bunker, het satellietwrak en het End Lab) komt
  ongeveer **10 keer per 5000 x 5000 blokken** voor; dat getal staat in het configbestand onder `[worldgen]`
  (`towersPer5000` enzovoort) en geldt voor chunks die nog niet bestaan. Een toren staat op vlakke grond op de goede hoogte,
  nooit in het water en nooit half op een verhoging (`towerMaxSlope`, standaard 2 blokken verschil); bestaande torens uit
  oudere werelden die onder de grond staan, blijven zoals ze zijn. Door de biomes en het terrein zie je er soms minder.
- De toren wordt **bewaakt**. Op de beveiligingsverdieping staat de **Security Core**
  (een serverkast met een rood lampje, in de rij serverkasten). Die beschermt alles tot 200
  blokken om zich heen, dus de hele toren (zie "Het bereik van een kern" hieronder):
  - **beveiligingstorentjes** (wit met rood) bij de lift in de lobby, op de
    beveiligingsverdieping en in de kluis schieten op iedereen die binnenkomt (niet in creative);
  - in de **hangar** vliegen vier **security drones** die DLA zelf programmeerde (zie "Security
    drones" hieronder). Ze schieten op iedereen die ze zien (niet in creative), ook zonder PvP.
    Wat je neerschiet, komt niet terug: de kern maakt geen nieuwe.
  De kern is heel sterk (slopen kan met diamant, maar duurt lang). Wie hem **hackt**, krijgt de
  toren: dan brandt het lampje groen, zijn DLA's drones van jou, laten torentjes en laserwanden
  jou en je vrienden met rust, en bewaken ze de toren voor jou. Andere spelers vallen ze dan alleen
  aan als PvP aan staat.
- Alle beveiliging draait op **stroom** van de verborgen krachtcentrale op de
  beveiligingsverdieping (een dicht blok met een mantel van **obsidiaan**; in een toren uit kamers is dat de
  **generatorkamer**, zie "Torens en bunkers uit kamers"). Daarin zit de
  **stroomkast**: een schakelaar voor de lasers en de kluis, en een voor de beveiliging (de
  kern, de torentjes en via de koperen zuil van de lift ook de lobby). Zonder stroom hangen de
  lopen van de torentjes omlaag. De
  kabels lopen verborgen in de vloeren: met de bril zie je ze door de vloer heen, en met een
  **schaar** knip je ze door (eerst de vloer openhakken).
- **Zonder stroom staat een security core uit** (sinds 28 november): zijn desktop gaat niet open, ook niet voor de
  eigenaar, en je kunt hem niet hacken ("No power: this security core is off"). Wie de stroom uitschakelt (de stroomkast, de
  reactor opblazen, een kabel doorknippen), legt dus de torentjes, de lasers en de zone plat, maar moet de kern weer stroom
  geven voor hij hem kan overnemen: zet er een generator naast. Weghakken en meenemen kan wel. Valt de stroom weg terwijl je
  hackt, dan gaat de terminal dicht; je voortgang blijft op de laptop. Sinds 1 december doet een kern zonder stroom ook verder
  niets: een **beveiligingstorentje** met zijn eigen generator schiet niet (net als zijn drones en de schermmuur), de
  telefoon vraagt geen PIN, de Zone Marker en de Autoscan veranderen zijn zone niet, de app Training start niets,
  een mislukte hack van een lezer laat geen alarm afgaan, een Relay Emitter en je bril schakelen niets op zijn netwerk, en
  zijn **forwards** werken niet ("its core has no power" in Forward en Devices).
- **Hacken** doe je met een **Hacking Laptop** (drie zwarte glasruiten, redstone met een
  computerchip ertussen, drie ijzer; een bril heb je er niet voor nodig). Klik ermee op de kern:
  je zet de laptop **opengeklapt bovenop de kern** (er moet daar dus plek zijn), het alarm gaat
  af en DLA's drones komen kijken (als ze bij je kunnen komen). Op je scherm opent de **terminal** van de laptop, waarin je
  commando's typt (Enter = uitvoeren, **Tab** = aanvullen, pijltje omhoog = vorige commando,
  scrollwiel = terug, `help` = wat je hier kunt):
  1. **Recon**: `scan` laat de poorten zien, maar ze staan allemaal op "filtered". Lees het
     firewall-logboek met `logs`: daar staan twee poorten die voor onderhoud open zijn gezet...
     en één daarvan is later weer dichtgezet. `connect <poort>` op de goede.
  2. **Breach**: een geheugendump met acht woorden tussen de tekens die op elkaar lijken. Eén is
     het wachtwoord: typ het woord (of `login <woord>`). Fout? Dan zie je welke letters op
     dezelfde plek staan als in het wachtwoord (`ROCKET -> ____ET`), streept de terminal de
     woorden door die daardoor niet meer kunnen, en zegt hij welke er nog over zijn ("Still
     possible"). Meestal heb je het in 2 of 3 keer. Na vijf fouten is hij even geblokkeerd en
     krijg je een nieuwe dump.
  3. **Search**: nu ben je binnen, en DLA heeft een briefje achtergelaten: `README.txt` (lees het
     met `cat README.txt`). Er staan geen kant-en-klare commando's in, wel alle aanwijzingen: de
     geheime naam van het beveiligingsprogramma staat in de security-config in `/etc`, een paar
     programma's in `ps` klinken alleen maar als beveiliging (nep), en je neemt het over met zijn
     nummer. `cat` vindt een bestand ook zonder het hele pad, en een foute poging zegt wat je moet
     doen (typ je de naam in plaats van het nummer, dan zegt hij dat het nummer in `ps` staat).
  4. **Override**: `override <nummer>` opent de console van het beveiligingsprogramma. `status`
     laat zijn instellingen zien. Zet eerst de waakhond uit met `disable watchdog` (anders zet hij
     de eigenaar meteen terug), en maak jezelf dan eigenaar met `set owner <jouw naam>` (`whoami`
     zegt hoe je heet; Tab vult het aan).
  Het spel loopt ondertussen door, en de beveiliging schiet op je. **Je voortgang staat op de
  laptop**: druk je op Esc, loop je weg (verder dan 6 blokken) of ga je dood, dan gaat alleen het
  scherm dicht. Rechtsklik op de laptop en je gaat verder waar je was (ook na opnieuw inloggen).
  Alleen wie de laptop neerzette, kan hem gebruiken. Is de toren van jou, dan klap je de laptop
  dicht en zit hij weer in je rugzak; breek je hem eerder af, dan krijg je hem ook terug (maar
  begin je opnieuw).
  Sinds 15 november wist een overname ook echt de toegang: de spelers die de vorige eigenaar vertrouwde en zijn
  wachtwoord zijn weg (zet zelf een nieuw wachtwoord in Settings), en de mappen en notities blijven staan. Omdat het
  wachtwoord weg is, hangt er ook geen enkele bril meer aan dit datacenter.
- De laptop is ook je **laptop voor op afstand**: rechtsklik ermee in de lucht en log met het IP en
  het wachtwoord in op de desktop van een kern, waar je ook bent (zie "Je desktop van overal" in
  hoofdstuk 5).
- **Te luid of te stil? De balk "I.M.T Technology"** (sinds 27 november). In **Opties > Muziek & geluid** staat naast
  "Stem/Spraak" een eigen schuif voor alles wat de mod laat horen: wapens, drones, de satelliet, schilden, Speakers, de
  piepjes van je bril, de geluidjes in How it works en de stem van I.M.T. Hij staat standaard op **50%**: alles is dus
  zachter dan vroeger. Op 100% klinkt alles zoals vóór deze update, op 0 (OFF) hoor je niets meer van de mod. De
  schuiven van Minecraft zelf (Hoofdvolume, Blokken, Spelers...) blijven daarbovenop werken. Goed om te weten:
  - Het heel zachte zoemen van rayshields, ladende robots en drone-rotors is op 50% precies zo hard als het was.
  - Wat de mod van Minecraft leent (de klik van een hendel, de bel van een alarm, het geluid van een harnas aantrekken)
    volgt alleen de schuiven van Minecraft. Muziek speelt in je Spotify-app en volgt geen van beide.
  - De losse knoppen van vroeger in `imttech-client.toml` (`rayshieldHumVolume`, `robotHumVolume`, `droneRotorVolume`,
    `alarmSpeakerVolume`, `howToVolume` en `voiceVolume`) zijn vervallen; de stand van de balk staat daar als `imtVolume`.

---

## 3. Toetsen

| Toets | Wat het doet |
|-------|--------------|
| **G** | Het ronde I.M.T-menu (scrollen = ander tabblad): hier zitten alle snelacties van de bril |
| **V** | Inzoomen (vasthouden) |
| **Z** | Spraaktoets: ingedrukt houden en praten |
| **B** | Je rugzak openen (zie "Militaire rugzakken") |
| **Linker Alt** | Het wiel om snel te trekken (vasthouden) |
| **F6** | De skilltree van je vuurwapens |
| **R / U / H** (met een geweer of magazijn in je hand) | Herladen (de AWP en de 870: eerst doorladen, zie "De grote update 2.0") / unload / bekijken (zie "Vuurwapens") |
| **X** (met een vuurwapen in je hand) | De keuzeschakelaar: safe, semi, 3 schoten (MP5), auto (zie "De grote update 2.0") |
| **Scrollwiel** (terwijl je door een Sniper Scope richt) | In- en uitzoomen, van 1x tot 10x (zie "De grote update 2.0") |
| **W** (vasthouden, in een scherm, met je muis op een item) | How it works: de animatie van dat item |

**De snelacties van de bril hebben standaard geen toets** (sinds 2026-11-10, zo blijven er letters vrij
voor andere dingen). Je doet ze via het G-menu, of je zet ze zelf op een toets in **Opties > Besturing >
I.M.T**:

| Snelactie | In het G-menu | Vroeger |
|-----------|---------------|---------|
| Nachtzicht aan/uit | Tech | N |
| Ertsen-scan | Information | B |
| Vijanden door muren aan/uit | Information | H |
| Doelwit markeren waar je naar kijkt | Drones (Mark target) | R |
| Zwerm aanvalsdrones / één drone op één doelwit | Drones | J / L |
| Satelliet: precisieraket / bombardement / schuivende laser | Satellite & Arsenal | K / P / C |
| Stand down: alle aanvallen afbreken | Drones | , |
| Spionagedrone sturen / terugroepen, drone-camera | Recon drones | . / Y |
| Speler hacken, redstone-scherm | Tech | ; / ' |
| Navigatie, ping plaatsen, comms | Navigation | M / U / O |
| Laser cannon aan/uit, salvo mini-raketten | Combat | I / X |

Had je de mod al, dan zet hij je oude toetsen bij het eerste opstarten één keer om (alleen de toetsen
die nog op hun oude letter stonden; zelf gekozen toetsen blijven). In Opties > Besturing > I.M.T staan
ook "Cable X-ray on/off" (je eigen verborgen kabels door muren heen zien), "Zone border on/off" (de rand van je
zones), "Coordinates on/off" (je coördinaten in de bril), en de quickdraws en pouches van de vuurwapens
("Quickdraw: pistol", "Quickdraw: grenade", "Open the holster", "Open the grenade pouch", "Open the
magazine pouch", "Quickdraw: keycard from your neck"), ook allemaal standaard zonder toets.

---

## 4. Het G-menu

| Tabblad | Wat erin zit |
|---------|--------------|
| **Combat** | Laser cannon, mini-raketten, rayshield |
| **Satellite & Arsenal** | Precisieraket, bombardement, schuivende laser (kiezen = meteen vuren), satellietscherm (upgrades), arsenaal |
| **Drones** | Doelwit markeren (wat in je vizier staat), zwerm, één drone, escorte, escortevorm, stand down, markeringen wissen |
| **Recon drones** | Drone-camera, spionagedrone, meekijken, rapport |
| **Transport** | Zelf vliegen, autopiloot, vrachtdrone, iemand vervoeren |
| **Tech** | Redstone-relais, muziek (Spotify), hacken, nachtzicht |
| **Illusion** | Valse muur, nep-leger, onzichtbaar veld, stoppen |
| **Information** | Ertsen-scan, dreigingsscan, doelwit-analyse, kabel-xray (je eigen verborgen kabels zien), zonerand, Numbers (hoe grote getallen eruitzien: 5 000, 5.000, 5k...) |
| **Navigation** | Waypoints, ping, comms, coördinaten aan/uit (X, Y en Z rechtsboven; de icoontjes van drankeffecten staan dan eronder) |
| **Systems** | Eigendom overdragen, stem, spraakbesturing, het brein, commando's bewerken, spraaktekst, Datacenter (je bril verbinden met een kern) |

Wisselen van tabblad: scrollen, de pijltjes links/rechts, of meteen met de cijfers **1** tot
**9** en **0** (het tiende tabblad).

---

## 5. De grote functies

### How it works: animaties zoals Ponder (sinds 8 november)
Elk item dat meer doet dan in een recept gaan, krijgt een animatie die laat zien hoe het werkt, zoals
**Ponder** in Create (maar dan zelf gebouwd, zonder extra mod, in de kleuren van I.M.T).
- **Openen**: houd in eender welk scherm met voorwerpen (je inventaris, een kist, het creative-menu, de
  lijst van JEI) je muis op het item en houd **W** ingedrukt. In de tooltip staat "Hold [W]: How it works";
  die regel loopt vol en na 0,6 seconde gaat de animatie open. Typ je in een zoekvak, dan is W gewoon een
  letter. De toets verander je in **Opties > Besturing > I.M.T** ("How it works").
- **Het overzicht**: het knopje **?** rechtsboven in je inventaris (boven het craftraster) toont alle
  onderwerpen, per creative-tabblad. Een klik op een tegel opent de animatie. Een grijze tegel heeft nog
  geen animatie (bovenaan staat dan "no animation yet"); rechtsboven staat hoeveel er al klaar zijn.
- **Het scherm**: bovenaan het onderwerp, in het midden een klein wereldje waarin blokken op hun plek
  vallen, met tekstballonnen, een muis die laat zien waar je klikt (en met wat in je hand), kabels die
  getekend worden, gekleurde randjes, balkjes, en een **plaatje van het echte scherm** met pijltjes als een
  blok een scherm opent. Onderaan de tijdlijn in hoofdstukjes: **opnieuw**, **vorig** en **volgend
  hoofdstukje** (of de pijltjes links en rechts), **pauze** (spatie); klik op de tijdlijn om ergens heen te
  springen. **Slepen** draait het wereldje, **scrollen** zoomt, **rechtsklik** zet de camera terug, en
  **wijs je een blok aan**, dan zie je hoe het heet. Heeft een item meer animaties, dan blader je met de
  pijltjes bovenaan. **Esc** brengt je terug naar je inventaris, met alles nog zoals het was. In je eigen
  wereld staat het spel stil terwijl je kijkt.
- **Alles is er** (71 van de 71), per tabblad:
  - *Equipment*: de bril, het harnas (minder schade, vliegen, landen, de laser cannon), de mini-raketten, de
    drones van je arsenaal, de Illusion Jammer, de holster, de pouches en de slings, de militaire rugzakken, de
    MOLLE-pouches en de body armor.
  - *Weapons*: de lasergeweren, de Ion Blaster, EMP-granaten, fraggranaten, rook en de flashbang, de Remote EMP en
    Remote Frag, granaten terugwerpen (en ladingen verplaatsen), de Poison Grenade en het gasmasker, granaten uit een
    dispenser, de Glock 19, de MP5 en de AK-47, de AWP, de Remington 870, de Reloading Bench, en de armory (het Pegboard
    en de Ammo Box).
  - *Gun Parts*: de Gunsmith Table (een wapen uit zijn onderdelen bouwen, en onderdelen maken) en lasergeweren uit
    onderdelen.
  - *Attachments*: de attachments (twee animaties).
  - *Power*: de Power Battery, stroom maken (zonnepaneel en warmtegenerator), kabels maken (koperdraad, de
    Polymerizer en plastic), de Electric Furnace, stroomkabels, netwerkkabels met PoE en de switch, de Router, en de
    stroomkast.
  - *Interior*: de holotafel, de harnas-werkbank met zijn upgrades, barsten herstellen (Repair Paste, de Crusher en
    de Compactor), het laadstation, de HomeChargingPad, de Arc Lamp met de lichtschakelaar, en relais.
  - *Security*: de Security Core, computer en monitor, zones, de Block Reinforcer, handboeien, keycards en lezers,
    het codepaneel, autorisatiecodes en de Auth Console, de netwerkknop en -hendel, laserpoorten, de laserbrug, de
    schildkoepel, camera's en de schermmuur, de Speaker, torentjes, de Bypass Kit (lezers en panelen hacken, laserdraden
    knippen en zakkenrollen), de Hacking Laptop, de I.M.T Phone, forwarden en de Interdimensional Transmitter, de
    SD-kaarten, en de e-chest hack (het Soul Crystal, de Blood Drop en de machine).
  - *Robots*: een guard robot bouwen en programmeren, modules solderen en wat ze doen, security drones, de RC Car, het
    opslagsysteem (de Storage Interface, de Chest Sensor en de RC-Charger) en training.
  - *Datacenter*: serverracks en warmte en fans.
  In de animaties lopen ook wezens rond: jij (met je eigen skin, je holster en pouches, of in het harnas met
  blauwe straalvlammen onder je laarzen), een vreemde in je basis, een husk, een raiddrone, je eigen robots en
  drones (met hun onderdelen, hun modules en hun lichtjes), de drones van je arsenaal (rood als ze aanvallen,
  blauw als ze je bewaken), mini-raketjes die met hun neus naar hun doel draaien, een geboeide DLA-soldaat met
  zijn handen op zijn rug, en granaten die stuiteren en piepen; er is een EMP-puls, een rookwolk die niet door
  muren gaat, een flits, barsten in een muur, het hologram van de holotafel en van de harnas-werkbank. Wat
  naar de echte wereld kijkt (de kaart en de ertsen van de holotafel, het licht van de Arc Lamp 's nachts) is
  een plaatje uit het spel.
- Het geluid (een blok dat neerkomt) volgt de balk **I.M.T Technology** in Opties > Muziek & geluid (zie hoofdstuk 2).

### De bril draait op je datacenter, en is minder sterk (sinds 13 november)
I.M.T was te sterk. Drie dingen zijn daarom veranderd.

**1. De ertsen-scan wacht een minuut.** Vroeger 10 seconden, terwijl de ertsen 15 seconden zichtbaar bleven: je zag ze
dus altijd. Nu wacht hij 60 seconden (`scanner.oreScanWait`, in ticks).

**2. Geen drones uit je baan in de Nether en het End.** Je arsenaal hangt in een baan om de gewone wereld. Boven de
Nether en het End hangt niets, dus daar kun je geen drone oproepen. Wat wel kan: drones **meenemen**.
- De drones die **om je heen vliegen** als je door het portaal stapt (je **escorte** en je **zwerm**, tot 48 blokken
  van je af) gaan mee, en doen daar gewoon verder.
- Is zo'n drone daar klaar (je zet je escorte uit, de zwerm is om), dan vliegt hij niet naar zijn baan maar **wacht
  hij bij jou**: in je arsenaal staat hij op **With you**. Daarmee kun je daar **elke** drone-actie doen: een zwerm,
  één drone, de escorte, de verkenner, een spion, vervoer, vracht, een illusie. Nam je er vier mee, dan heb je er daar
  vier.
- Een **Drone** die je daar zelf lanceert (als item in je rugzak meegenomen) blijft ook bij je.
- Ga je **terug** naar de gewone wereld (door het portaal, of omdat je doodging), dan hangt alles weer in zijn baan.
- In het G-menu staat onder een drone-actie **NO DRONES HERE** als er daar niets bij je wacht, en in het arsenaal
  staan je drones in hun baan er grijs bij: **Out of reach**. De satelliet upgraden kan daar ook niet (je drones
  kunnen niet naar je satelliet).
- Ook je **satelliet** hangt in die baan: een satellietaanval kan in de Nether en het End niet. I.M.T zegt "No orbit
  above this world: your satellite cannot strike here", het kost niets, en in het G-menu staat **OUT OF REACH** onder de
  drie aanvallen. (Vroeger kon het daar ook al niet, maar dan met de melding dat het doel open lucht moest zien: die
  werelden hebben geen hemellicht.)
- Uitzetten: `drones.noOrbitInNetherAndEnd = false` (dan is het zoals vroeger; een satellietaanval heeft dan nog
  altijd open lucht boven het doel nodig, en die is er daar niet).

**3. De bril heeft een datacenter nodig.** Alles wat de bril **uitrekent** of **bewaart**, draait op een datacenter,
waar het ook staat (hetzelfde als waar het brein op draait). Sinds 15 november is dat het datacenter van de kern waarmee
je je bril **verbond**, met zijn IP en wachtwoord (zie "Je bril verbinden met een security core" hieronder).
- **Zonder datacenter** (of als het niet draait) staat er **NO DATACENTER** (of **DATACENTER OFFLINE**) in je HUD, en
  werkt alleen nog wat de bril en het harnas zelf doen: het beeld, nachtzicht, je schild, de laser cannon en de
  raketten, de camera van een drone waar je al door kijkt, berichten en pings. Stoppen kan altijd: uitzetten,
  terugroepen, landen en Stand down.
- **Wat het datacenter nodig heeft**: een satellietaanval, de ertsen-scan, elke opdracht aan je drones (zwerm, één
  drone, escorte aanzetten, verkenner, vervoer, vracht, iemand vervoeren), een doelwit markeren, hacken, een spion,
  illusies, relais van op afstand schakelen, navigeren, de dreigingsscan en de doelwit-analyse.
- **Rekenkracht** (CPU's en GPU's): een CPU telt 1, een GPU 2, maal wat je RAM voedt, en warm de helft. Dat is de
  "power" van de tegel BRAIN in de app Monitor. Elk verzoek neemt daar een stuk van zolang het bezig is:

  | Verzoek | Rekenkracht | RAM | Hoe lang |
  |---------|-------------|-----|----------|
  | Satellietaanval | 0,5 | 2 GB | 10 s |
  | Ertsen-scan | 0,5 | 1 GB | 5 s |
  | Een opdracht aan je drones, een hack starten, een illusie, relais schakelen | 0,25 | 250 MB | 2 s |
  | Navigeren | 0,25 | 500 MB | zolang je navigeert |
  | Dreigingsscan, doelwit-analyse (elk) | 0,25 | 500 MB | zolang ze aan staan |
  | Elke speler die je hackt, een spionagedrone | 0,25 | 500 MB | zolang het loopt |

  **Past het er niet bij**, dan zegt I.M.T "Datacenter ... is busy" (of "too weak", of "out of RAM") en gebeurt er
  niets: geen energie weg, en er begint geen wachttijd. Wacht even, zet iets uit, of steek er een CPU of GPU bij. Met
  één CPU (kracht 1) kun je bijvoorbeeld de doelwit-analyse aan laten, navigeren en een satellietaanval doen, maar niet
  alles tegelijk. In je HUD staat **DATACENTER 90%** (of meer) als het bijna vol is.
- **Bewaren** (SSD): elk **waypoint** neemt 250 MB op je SSD's (en 16 MB RAM zolang je bril op staat). Een nieuw
  waypoint heeft dus een datacenter met plaats nodig. **Wat je al had, blijft staan**, ook zonder datacenter: je kunt
  het nog hernoemen en weghalen. Het telt wel mee zodra je een datacenter hebt.
- **Valt je datacenter uit** terwijl je bezig bent, dan stoppen je navigatie, je hacks en je spionagedrone. De
  dreigingsscan en de doelwit-analyse blijven aan staan in je bril, maar tonen niets tot je datacenter er weer is.
- **In de app Monitor** zie je het: de tegel BRAIN telt mee wat de brillen vragen, RAM en SSD ook, en in de lijst
  RUNNING staat wat er loopt ("I.M.T satellite strike (jouw naam)"). Het maakt je racks ook warmer.
- **Creative** heeft geen datacenter nodig. Sinds 15 november kan het ook het datacenter van een ander zijn, als je zijn
  wachtwoord kent (zie hieronder).
- Alle getallen staan onder `[uplink]` in `config/imttech.toml`; `uplink.required = false` zet de hele regel uit.

### Je bril verbinden met een security core (sinds 15 november)
Je bril hangt niet meer vanzelf aan je sterkste datacenter: je **verbindt** hem met een security core, en dan draait alles
wat de bril uitrekent of bewaart, en ook het brein, op het datacenter van **die** kern.
- **Verbinden**: G-menu, tabblad **Systems**, **Datacenter**. Typ het **IP** van de kern (dat staat in zijn app Status) en
  zijn **wachtwoord**, en klik **Connect**. Het gaat zoals met de Hacking Laptop: de kern moet in dezelfde dimensie staan
  (of, sinds 21 november, in een andere dimensie een **Interdimensional Transmitter** met stroom hebben), stroom hebben en
  een wachtwoord (zet er een in Settings); een fout wachtwoord staat in zijn logboek, de eigenaar hoort het, en na 5 keer
  moet je even wachten. (Nachtzicht staat daarom sinds 15 november op het tabblad **Tech**.)
- **Je bril hoort bij het netwerk van die kern** (sinds 21 november): je redstone-lijst (G > Tech) toont de apparaten en
  groepen van dat netwerk, en alleen die schakel en hernoem je, ook met je stem. Een relais van een andere kern van jou
  niet. Zie "Eén netwerk per kern" hieronder.
- **Het wachtwoord is genoeg**: wie het kent, mag verbinden, ook zonder in Access te staan. Vertrouwd zijn (Access) is voor
  iets anders, zoals de kabels in de zone van de basis door de muur zien. Verbindt iemand anders dan de eigenaar, dan krijgt
  de eigenaar een bericht van I.M.T, en het staat in het logboek en in Messages.
- **De verbinding staat op de bril zelf** (in de tooltip: "Datacenter: dev-sec (10.x.x.x)"). Geef je je bril door, dan
  blijft hij verbonden; zet je een andere bril op, dan is die niet verbonden.
- **Een nieuw wachtwoord gooit iedereen eraf**: zet de eigenaar een nieuw wachtwoord (in Settings), dan moet elke bril die
  met het oude verbond opnieuw verbinden, ook die van de eigenaar zelf. In de HUD staat dan **DATACENTER PASSWORD
  CHANGED**. Ook een overname met de Hacking Laptop wist het wachtwoord, dus dan hangt er geen enkele bril meer aan.
- **Daarna** werkt het overal in dezelfde dimensie. Ben je in een andere dimensie dan je kern, dan alleen als je kern een
  Interdimensional Transmitter met stroom heeft (sinds 21 november, jouw antwoord: "Ook de bril heeft hem nodig"); zo niet,
  dan staat er **NO SIGNAL**. Is de kern weg, dan staat er **NO DATACENTER**.
- Wie aan **jouw** serverruimte hangt, neemt rekenkracht en RAM van jouw datacenter, en zijn waypoints staan op jouw SSD's.
  In de app **Monitor** zie je onder RUNNING wiens bril eraan hangt ("Glasses: Lotte, Senne").
- **Niet verbonden**: in je HUD staat **DATACENTER NOT CONNECTED**, onder de acties in het G-menu **NOT CONNECTED**, en
  I.M.T zegt hoe je verbindt. Ook wie al een datacenter had, verbindt zijn bril één keer.
- **Loskoppelen**: de knop **Disconnect** in hetzelfde scherm. Een ander IP verbinden vervangt de vorige verbinding.
- Onder de optie Datacenter in het G-menu staat de naam van je kern (groen als het draait, **CONNECT** als je bril nergens
  aan hangt, **RECONNECT** na een nieuw wachtwoord), en in het scherm zelf "On dev-sec (10.x.x.x): online".
- **Creative** heeft nog altijd geen datacenter nodig. Met `uplink.required = false` staat de regel uit (dan draait het
  brein, als je bril nergens mee verbonden is, op je sterkste eigen datacenter, zoals vroeger).

### Het drone-arsenaal
Drones komen niet meer uit het niets: je moet ze **bouwen**. Craft een **drone**
(een computerchip, 5 ijzer, 2 redstone en een amethist) en gebruik hem: hij schiet de lucht in
naar een baan om de planeet. Daar wacht hij tot je hem nodig hebt, waar je ook bent.

Alles wat drones gebruikt — de zwerm, de escorte, de verkenner, de spion, transport, vracht
en de illusies — haalt ze uit dat arsenaal. Hangt er niets meer, dan vertrekt er niets, en zegt
I.M.T dat (je raakt dan geen energie kwijt).

Open het arsenaal met **G > Satellite & Arsenal > Arsenal**. Per drone zie je hoe heel hij nog is en waar
hij uithangt:

- **In orbit** — klaar voor gebruik. Met **Recall** komt hij in een boog uit de lucht en landt
  hij voor je. Roep je er meer terug, dan landen ze naast elkaar.
- **On a job** — nu ergens bezig. Daar valt niets aan te doen tot hij terug is (of gebruik
  "stand down"). Is hij klaar, of raakt hij zijn opdracht kwijt (iets haalt hem weg, jij gaat door een portaal, hij
  staat 2 seconden stil), dan hangt hij vanzelf weer **In orbit**.
- **Grounded** — hij staat naast je te wachten. **Rechtsklik** erop om hem te repareren met
  ijzer uit je rugzak (één staaf is 3 levenspunten). Is hij weer heel, dan stijgt hij bij de
  volgende klik op. **Shift + rechtsklik** stuurt hem meteen omhoog, ook als hij nog stuk is
  (de knop **Launch** in het scherm doet hetzelfde).
- **With you** — alleen in de Nether en het End (sinds 13 november): hij kwam met je mee door het portaal en wacht
  bij jou. Daar is hij klaar voor gebruik (ook **Recall** werkt). Je drones **In orbit** staan er daar grijs bij als
  **Out of reach**: die kunnen er niet bij. Zie "De bril draait op je datacenter, en is minder sterk" hierboven.

Schade blijft bewaard: een drone die gehavend terugkomt, gaat gehavend weer de lucht in tot je
hem repareert. **Vanzelf herstelt een drone nergens**, ook niet in zijn baan: alleen ijzer maakt hem
weer heel (roep hem terug en rechtsklik op hem; `drones.repairPerIngot`). Op een Drone Dock komen drones uit je
arsenaal niet meer: die is sinds hoofdstuk 25 voor je eigen security drones. Wordt een drone **neergehaald**, dan is hij weg — je krijgt ongeveer 10% van de
bouwkosten terug als schroot op de plek waar hij viel, de rest kost je een nieuwe drone.

### Drones in het veld
Ze komen **van heel hoog** aanvliegen: standaard 96 blokken boven je, in een boog met een
streep vonken achter zich aan. Ze beginnen een stuk opzij, duiken steil naar beneden, buigen
af en remmen rustig af bij hun doel (een zwerm waaiert zo van alle kanten binnen). Zit er een
plafond boven je (een grot, een kelder), dan komen ze zo hoog als er ruimte is. Klaar met hun werk? Dan stijgen ze net zo hoog weer op en verdwijnen
in de lucht — ze lossen niet ter plekke op. Pas als ze boven zijn, staan ze weer klaar in je
arsenaal.

Een drone die bezig is, houdt het stukje wereld rond zich wakker, zoals een speler: zo vliegt een **vrachtdrone** ook
naar een kist die ver weg staat gewoon door (vroeger viel hij stil zodra hij te ver van je weg was). Bij een rit
(**Fly with drones**) gaat er sinds 27 november alleen nog de drone mee die je draagt: de twee die er vroeger naast
vlogen en niets deden, zijn weg. Ga je door een **portaal**, dan gaan je escorte en je zwerm
met je mee (sinds 13 november); de rest vliegt terug naar zijn baan.

Hoe hoog precies staat in `config/imttech.toml` (`drones.orbitHeight`). Hoeveel drones er maximaal in een
zwerm passen staat daar ook (standaard zwerm 16 en escorte 8) — maar je arsenaal bepaalt
hoeveel het er echt worden.

- **Markeren** (G > Drones > Mark target, of je eigen toets, bv. R): wat in je vizier staat (nog eens = weg, tot
  10 tegelijk). Een markering blijft staan tot het doelwit doodgaat, uitlogt of naar een andere wereld gaat, of
  tot je **Clear marks** of **Stand down** doet, hoe ver het ook wegloopt (sinds 12 november; vroeger was hij weg
  op 128 blokken). Kijk je naar niets, dan gaan **één drone**, de **spionagedrone**, **iemand vervoeren** en de
  satelliet (**precisieraket** en **bombardement**) op je **laatst gemarkeerde** doelwit: markeer iemand en stuur
  er later iets op af. Elk houdt zijn eigen bereik (één drone en de spion 96 blokken, vervoeren 64, de satelliet
  zijn upgrade); is je markering verder, dan zegt I.M.T hoe ver. Kijk je naar een wezen, dan gaat het altijd op
  dat wezen. De satelliet richt op je markering ook als je naar een blok kijkt: wil je een plek raken, doe dan
  eerst Clear marks. De schuivende laser trek je altijd van punt naar punt. Hacken blijft "kijk naar een speler":
  die moet je toch in het oog houden.
- **Zwerm**: valt je gemarkeerde doelwitten aan (die binnen 128 blokken), of verdedigt je.
- **Eén drone**: goedkoop, jaagt op één doelwit tot het dood is.
- **Escorte**: vliegt met je mee en schiet op wat jou aanvalt. Met **G > Drones > Formation**
  kies je de vorm: **Orbit** (rondcirkelen), **Shield** (een snel draaiende ring dicht om je
  heen: wat op je af komt, raakt eerst een drone), **Arrow** (een V schuin boven en achter je)
  of **Circle** (een wijde ring). In Shield en Arrow blijven ze in formatie als ze schieten.
- **Stand down** (,): alles stopt meteen.

### Spionagedrone (.)
Volgt iemand 10 minuten stiekem:
live positie op je kompas, elke 30 seconden een rapport, een logboek van alles wat hij doet,
en je kunt live meekijken (tot ongeveer 110 blokken; verder weg stuurt Minecraft de drone niet
naar jouw spel).

Sinds 27 november is hij **te zien** (eerst was hij voor iedereen onzichtbaar): een kleine drone met een wit lampje.
Hij blijft uit beeld door waar hij hangt: 10 blokken achter zijn doelwit en 6 erboven, en hij komt en gaat zonder
vonken of geluid. Loop je gewoon door, dan hangt hij achter je. Draai je je om, dan zie je hem een paar tellen hangen
terwijl hij naar achter je rug schuift: dat is je kans. Je haalt hem neer met alles wat een drone raakt (een boog,
een wapen, een zwaard als je erbij kunt; hij heeft 12 levens, zoals elke drone), en torentjes en security drones van
een basis schieten op de spionagedrone van een indringer. Wie hem stuurde, hoort dan "Spy drone tailing ... was shot
down", krijgt zijn rapport toch, en leest in de laatste regel wie het deed; de drone is hij kwijt (wat schroot valt
op de grond). Voor een opdracht neemt I.M.T je beste drone: een gehavende drone rookt en valt meteen op. De afstand
staat in de config (`[recon] spyTailDistance`, `spyTailHeight`, `spyHideAngle`, `spySneakSpeed`).

### Transport
- **Zelf vliegen**: een drone tilt je op. Je vliegt de kant op waar je **kijkt**, spatie geeft
  extra lift, sprinten is sneller, **sluipen (shift) = landen**.
- **Autopiloot**: naar je huidige waypoint. Kies je onderweg een ander waypoint (of je sterfplek), dan draait de
  drone bij en vliegt hij daarheen (hoofdstuk 139); I.M.T zegt "New destination. Changing course."
- **Landen** gaat altijd hetzelfde, hoe de rit ook stopt (sluipen, "Land" in het G-menu, een lege batterij, je bril
  af, na 5 minuten, een EMP, of aangekomen): de drone zakt met je mee en laat je pas los als je voeten vlak boven de
  grond zijn. Geen zweefval, dus ook op een server geen "Flying is not enabled". Boven de leegte (het End) of boven
  lava begint hij er niet aan; vlieg dan eerst ergens anders heen. Wordt je drone kapotgeschoten, dan val je wel.
- **Vrachtdrone**: leegt de kist waar je naar kijkt en brengt alles naar je waypoint.
- **Iemand vervoeren**: pakt een speler (alleen met PvP aan), dier of monster op.

### Satelliet
Drie aanvallen, elk apart in **G > Satellite & Arsenal**: kiezen = meteen vuren (geen standen om in te
stellen); wat nog op slot zit, staat er als LOCKED. Je kunt ze ook elk op een eigen toets zetten
(Opties > Besturing > I.M.T; standaard geen toets, vroeger K, P en C).
- **Precisieraket** — een echte raket die uit de ruimte neerkomt: veel schade, **geen**
  blokschade. Heb je vanaf het begin.
- **Bombardement** — een regen van raketten rond het doel, met flinke kraters. Eerst vrijspelen.
- **Schuivende laser** — een streep die over de grond kruipt, van een begin- naar een eindpunt
  dat jij kiest: kijk naar het begin en kies **Sweeping laser** (daar komt een markering), kijk naar
  het eind en kies hem nog eens (ertussen staat er PICK END onder). Een beginpunt blijft een halve
  minuut bewaard, of tot je een van de andere twee gebruikt. Eerst vrijspelen.
Eerst verschijnt een rode richtstraal; de raket vertrekt zo dat hij inslaat als het aftellen op
nul staat (je hoort hem aankomen). Hij volgt bewegende doelwitten (lock-on), richt tot 500
blokken, en je kunt ook op je waypoint of je laatste ping mikken. Bij de inslag komt er een
schokgolf en schudt je beeld. Zet je het bombardement zelf op P (in gewoon Minecraft "sociale
interacties"), dan is P met een werkende bril op van I.M.T

De satelliet hangt in een baan om de gewone wereld. In de **Nether** en het **End** kan hij niet inslaan (sinds 13
november een eigen regel: "No orbit above this world", en OUT OF REACH in het G-menu), en upgraden kan daar ook niet.

**Upgraden** doe je in het satellietscherm (G > Satellite & Arsenal > Satellite). Zes onderdelen, elk tot
niveau 10: de drie aanvallen (vrijspelen, dan sterker), opladen (kortere wachttijd), kracht (meer
schade voor alles) en richten (sneller richten, verder weg). Een niveau kost spullen uit je
rugzak (ijzer, redstone en computerchips; later goud, diamant en netherite), en een paar drones
uit je arsenaal brengen ze naar boven — die komen daarna gewoon terug. De satelliet zelf krijgt
er zichtbaar onderdelen bij: langere zonnepanelen, raketkokers, een kanon, een grotere schotel.
In creative zet de knop **Max all** alles in één keer op 10.

### Redstone-relais (')
Craft een **I.M.T-relais**, zet het naast een deur, lamp, zuiger of trechter en klik er
rechts op (daar heb je je bril niet voor nodig) om het een **naam** te geven. Die naam staat (sinds 21
november) op het **netwerk van de kern** waar het relais bij hoort. Daarna kan I.M.T het aan- of uitzetten,
omschakelen of een korte puls geven — per relais of per hele **groep** — met een bril die met die kern
verbonden is, met je stem, of met een diagram op die kern. Met je stem (in het Engels): *"turn on the front
door"*, *"turn off the trap"*, *"pulse the gate"*. Heet je relais zoals een functie van je bril ("shield", "radar"),
zeg dan *"device shield on"*: met "device" ervoor is het altijd het apparaat.

- **Van jou**: een relais is van wie het neerzet. Alleen jij kunt zijn scherm openen (een naam, Invert,
  Pulse); een ander hoort van wie het is. Van op afstand schakelen en hernoemen kan sinds 21 november
  iedereen wiens bril verbonden is met de kern van zijn netwerk (wie het wachtwoord kent, zoals een vriend).
- **Groepen in groepen**: een relais zit in hooguit één groep, en een groep in hooguit één andere
  groep. Zo bouw je een boom:

  ```
  base
    visitors
      cafe
      storage
    restricted
      security room
      power room
  ```

  Zet je `base` aan, dan gaat alles eronder mee. Een groep kan nooit (via een omweg) in zichzelf:
  zit `temp` in `base`, dan kan `base` niet in `temp`. Groepen stel je alleen in op de **Security
  OS-desktop**, in de app **Groups** (jouw wens van 16 oktober): dezelfde boom, met je relais erin. Sinds
  21 november zijn het de groepen van het netwerk van **die kern**: iedereen die zijn bril met die kern
  verbindt, ziet dezelfde namen en groepen, en je diagrammen ook.
  Sleep een relais of groep op een groep om hem erin te zetten, of op de bovenste regel om hem uit
  elke groep te halen. Met **New group**, **Rename** en **Delete** bovenaan doe je de rest (een
  groep weggooien laat wat erin zat een laag omhoog schuiven). Wat je zo instelt (een relais
  hernoemen, weghalen of omkeren; een groep maken, verplaatsen, hernoemen of weggooien) bevestigt
  I.M.T alleen nog in je HUD ("Relay 'Lab door' saved in group 'lab'."): ze leest het niet meer voor
  (20 november, jouw wens: "dat moet je niet zeggen"). Wat niet lukt, hoor je nog wel.

  Het redstone-scherm (G > Tech) toont alles als een boom, met per groep **ON**, **OFF** en
  **PULSE**; onderaan staat waar je groepen instelt. In het scherm van een relais zie je onder
  **Group** in welke groep het zit. (Tot 14 oktober waren dit tags; een oude wereld houdt van elk
  relais de eerste tag als groep.)
- **Invert**: in het scherm van een relais zet de knop **Invert** het om: dan geeft het redstone
  als het **uit** staat. Je ziet het aan een rode rand om het lampje. Je moet ernaast staan (sinds 21
  november ook met je bril op).
- **Aan het netwerk** (sinds 14 november): een relais dat je **vanaf nu** neerzet, luistert alleen van
  op afstand (je bril, je stem, een diagram, een relay emitter) als het aan een netwerk hangt: een
  **Router** binnen 32 blokken, of een netwerkkabel naar je kern. Stroom heeft het niet nodig. In zijn
  scherm staat **Network: connected** of **No network**; de knop **Pulse** in dat scherm werkt altijd
  (je staat ernaast). Zonder netwerk zegt I.M.T dat ("... has no network"). **Relais die er al stonden,
  werken zoals vroeger.** Wil je dat ook die een netwerk nodig hebben, zet dan in `config/imttech.toml`
  onder `[network]` `oldRelaysNeedNetwork = true`. (Met `required = false` heeft niets een netwerk
  nodig, ook een nieuw relais niet.)
- **Relay emitter** (een relais, een comparator en redstone): het omgekeerde van een relais. Geef
  hem redstone (een knop, hendel, drukplaat...) en hij schakelt jouw relais. In zijn scherm typ je
  de naam van een relais of een groep, en kies je **Follow** (redstone aan = aan, uit = uit),
  **Toggle** (elke keer omschakelen) of **Pulse** (elke keer een korte puls). Hij is gratis, heeft
  geen bril nodig en werkt ook als jij offline bent. Alleen wie hem neerzette, kan hem instellen.

### Hack player (;)
Kijk een speler aan en hack hem. Daarna zie je zijn **privéberichten** (/msg, /tell, /w,
/teammsg en I.M.T-comms) — ook de antwoorden van anderen — in een ballonnetje boven zijn
hoofd. Je ziet het alleen als je hem echt kunt zien (binnen 64 blokken, geen muur ertussen, en
hij moet in je beeld staan). Max 3 spelers tegelijk. Server-eigenaars kunnen dit uitzetten met
`rules.hackAllowed = false` in `config/imttech.toml`.

### Stroom en kabels
Zonnepanelen en warmtegeneratoren maken stroom. Met **stroomkabel** breng je die naar alles wat
stroom gebruikt: het laadstation, de laserzender, de holotafel, de schildkoepel, de torentjes... Een
apparaat dat direct tegen een generator staat, heeft geen kabel nodig. Een apparaat haalt zijn stroom
eerst bij de generator die het meest heeft.

**Kabels maken (sinds 12 november).** Een kabel is koperdraad met plastic eromheen:
- **Copper Wire**: een koperstaaf in de **Crusher** geeft 3 koperdraad (zie "Barsten herstellen"
  voor de Crusher zelf). Koperdraad van een andere mod (de tag `c:wires/copper`) werkt ook.
- **Polymer**: uit de **Polymerizer** (ijzer, een emmer, glas, een computerchip en een oven), een
  machine op netstroom zoals de Crusher. Hij heeft een **watertank** van 4 emmers: rechtsklik met een
  emmer water (je houdt de lege emmer over), leg een emmer water in zijn emmervakje (de lege emmer
  blijft liggen), of pomp water erin met buizen van een andere mod (Create...). Kool of houtskool erin:
  per kool gaan er 250 mB water uit en komen er 2 polymeer bij, in 5 seconden, voor 40 FE per tick.
  Zijn scherm toont de tank (met de muis erop: hoeveel mB). Trechters doen van boven of opzij kool en
  emmers water erin, en halen van onder het polymeer en de lege emmers eruit.
- **Plastic**: polymeer smelten in een **oven**.
- **Power Cable**: koperdraad + plastic = 8 stroomkabels.
- **Network Cable**: koperdraad + een stroomkabel + plastic = 4 netwerkkabels.
- **PoE Cable**: een stroomkabel + een netwerkkabel + plastic = 2 PoE-kabels.

De getallen van de Crusher en de Polymerizer staan in `config/imttech.toml` onder `[materials]`.

**De Electric Furnace (sinds 12 november).** Een oven op netstroom in plaats van brandstof, dezelfde soort
kast als de Crusher (ijzer, 2 koperdraad, een oven en een computerchip). Hij smelt **alles wat een gewone
oven smelt** (erts, eten, zand, polymeer tot plastic, ook de recepten van andere mods), **twee keer zo
snel** (5 seconden per erts), voor 40 FE per tick, alleen zolang hij smelt. Zet hem tegen een generator of
sluit hem aan met een stroomkabel (geen PoE: hij hoort niet in een netwerk). Terwijl hij werkt, gloeien de
spiralen achter zijn venster oranje en geeft hij licht zoals een brandende oven. Zijn scherm: links wat
erin gaat (leeg: om de beurt een vaag ruw ijzer, zand en polymeer), een pijl die oranje volloopt, de
gloeispiraal eronder, en rechts het resultaat. De **ervaring** krijg je als je het resultaat eruit haalt,
net als bij een oven; breek je hem af, dan komt de opgespaarde ervaring vrij. Trechters doen er van boven
of opzij iets in en halen het resultaat er van onder uit (buizen en lopende banden van Create ook). Hoe
snel hij is, staat onder `[materials]` (`electricFurnaceSpeed`, 1 = even snel als een oven), en zijn
stroom onder `[power]` (`electricFurnace`).

**Forge Energy (sinds 4 november).** Alle stroom is **FE**, dezelfde eenheid als Create Crafts &
Additions, Mekanism en de meeste andere techmods, en met dezelfde schaal: een zonnepaneel maakt
**24 FE per tick** in de volle zon (zoals het zonnepaneel van Mekanism), een warmtegenerator op
brandstof 100 FE per tick, de bril houdt 100.000 FE. Alles is tien keer zo groot als vroeger (toen
heette het SE), en de balans is precies dezelfde: een oude wereld, een oude bril, een oud
configbestand en een oude robot rekenen zichzelf bij het laden om (het configbestand krijgt
`energyUnits = 2` onder `[power]`). Daardoor werken onze blokken samen met die mods:
- Een **kabel of machine van een andere mod** tegen een zonnepaneel, warmtegenerator of (vanaf
  hoofdstuk 47) de batterij trekt er FE uit, en zo'n generator **duwt** zelf ook elke tick FE in
  alles ertegen dat het aanneemt (tot `fePushRate` per tick).
- Elk **apparaat van ons** (een laserzender, een camera, een serverrack, de kern...) neemt FE aan
  van een vreemde kabel ertegen, in een klein buffertje (`feDeviceBuffer`), en gebruikt dat eerst,
  voor het ons eigen net aanspreekt. De HomeChargingPad vult zo zijn batterij.
- Een **energiekubus of accumulator** van een andere mod naast een apparaat of een getekende kabel
  van ons telt als generator op ons net.
De getekende kabels zelf zijn geen blokken, dus een vreemde kabel sluit aan op onze blokken, niet
op onze kabels.

**De Power Battery (sinds 4 november, zoals de inductiematrix van Mekanism).** Een multiblok die je
stroom opslaat, en sinds dit hoofdstuk **de enige plek waar je het hele stroomnet ziet**: een
zonnepaneel of warmtegenerator zegt alleen nog wat hij zelf maakt en opslaat.
- Bouw een **dichte doos van Battery Casing** (acht ijzer rond een computerchip = 8 stuks), van
  3 × 3 × 3 tot 18 × 18 × 18. Een wandblok mag ook **Battery Glass** zijn (glas rond een casing = 4),
  dan zie je de cellen erin; glas naast glas hangt aan elkaar als één raam met één rand (zoals het
  framed glass van Create). Zet **Battery Cells** binnenin (vier redstoneblokken en vier ijzer rond
  een chip): elke cel is **1.000.000 FE** opslag (`[power] batteryCellCapacity`); lucht erin mag ook.
  Minstens één **Battery Port** in de wand (koper, een kabel, een casing en een chip): daar sluiten
  je kabels aan (en de kabels van andere mods). Meer poorten mag; ze delen dezelfde stroom.
- De batterij **laadt vanzelf** met wat de generatoren op haar net over hebben boven hun reserve van
  50% (`stationGridReserve`), tot `batteryChargeRate` (2.000 FE) per tick. Apparaten halen hun stroom
  bij wie het meest heeft, dus meestal uit de batterij: zo vang je nachten en pieken op.
- **Rechtsklik** op eender welk blok van de batterij opent haar scherm: **STORED** (balk en getallen),
  wat het net per tick **maakt**, **gebruikt** en **tekortkomt** (met de knop /tick ook per seconde,
  minuut of uur), het oordeel ("Enough: 17 per tick to spare", of hoe lang de batterij het nog
  volhoudt), een **grafiek** van de laatste 5 minuten (groen gemaakt, oranje gebruikt), en de
  lijsten **GENERATORS** (per soort, met wat ze maken) en **DEVICES** (per soort, de grootste
  verbruikers eerst). Klopt de doos niet, dan zegt het scherm wat er mist ("The wall is not closed:
  Air at 12 64 -30").
- Breek je een wandblok, dan is het geen batterij meer tot je het dichtmaakt; de stroom blijft bewaard
  in de laagste poort.
- Alle blokken van de batterij breek je met een **pickaxe** (met ijzer in een kleine seconde), en ze
  vallen terug als item.

Kabels zijn **geen blokken**: je **tekent** ze.
- Neem de kabel in je hand, **houd de rechtermuisknop ingedrukt** en kijk rond: waar je kijkt,
  komt een dun kabeltje te liggen, over de vloer, tegen een muur op, onder een plafond. Kijk je
  een stuk verder, dan trekt hij netjes een lijn (langs de oppervlakken). Elk stukje kost één kabel.
- Hij sluit aan op het **dichtstbijzijnde stuk** van de kabel die je aan het trekken bent: kijk je
  terug naar je kabel, dan komt er niets bij, en kijk je er vlak naast, dan één stukje.
- Een kabel gaat door hooguit **3 blokken muur** na elkaar; is de muur dikker, dan zoekt hij een weg
  eromheen. Ligt je kabel **meer dan 24 blokken** van waar je kijkt (langs de assen geteld, dus schuin
  al vanaf zo'n 17; je keek even in de lucht en liep door, of je werd geteleporteerd), of achter een
  dikke muur zonder weg eromheen, dan begint hij daar een **nieuwe lijn** en zegt hij dat boven je
  werkbalk ("New cable line"). Trek het stuk ertussen dan zelf, anders zit er een gat in. (Vroeger trok
  hij dan een lange rechte lijn dwars door de muren, en ging je hele rol in één keer op.)
- Ga je met de knop ingedrukt door een portaal, dan stopt de rol. (Vroeger bleef hij in de andere
  wereld kabel leggen waar je keek, tot je opnieuw klikte.)
- Kabels **van dezelfde soort** die naast elkaar liggen zitten aan elkaar vast; een apparaat naast
  een kabel (of er bovenop gezet) ook. Een stroomkabel, een netwerkkabel en een PoE-kabel zitten
  **nooit** aan elkaar vast (sinds 12 november): van de ene soort naar de andere gaat het alleen via
  een blok, zoals de Security Core die met één stroomkabel al zijn PoE-kabels voedt.
- Omdat het geen blok is, kun je er gewoon **blokken overheen bouwen**: bouw een muur of vloer
  over een kabel en hij loopt erin door. Zo werk je kabels weg. Verborgen kabels zie je alleen
  **met de bril op**: dan lichten ze op door de muur heen (tot 24 blokken ver): een stroomkabel
  grijs, een netwerkkabel wit en een PoE-kabel gloeiend groen. Dat zet je aan of uit met
  **G > Information > Cable X-ray** (of geef het een eigen toets in Opties > Besturing > I.M.T:
  "Cable X-ray on/off"). Met de xray aan zie je dichtbij ook **open** kabels door een muur heen
  (een kabel in de kamer ernaast), en de stroom en signalen die erover lopen.
- Door een muur heen zie je alleen **je eigen kabels** (die jij legde, waar ze ook liggen) en **alle kabels in
  een zone waar jij mag bouwen** (je eigen zones en die van wie jou vertrouwt). De kabels van een ander buiten
  jouw zones zie je niet door de muur, en ook de stroom en signalen erover niet: zo kijk je niet zomaar in
  iemands basis. Kabels van vóór 12 november zijn van niemand: die zie je alleen nog in je zone (of leg ze
  opnieuw).
- Er zijn **drie soorten kabel**: de stroomkabel (grijs), de **netwerkkabel** (wit) en de
  **PoE-kabel** (groen, stroom en netwerk samen). Ze mogen op dezelfde plek liggen (dan liggen ze
  netjes boven elkaar) zonder elkaar te raken. Een blok dat in een netwerk kan (de kern, lezers,
  panelen, camera's, torentjes, laserzenders, racks, computers, de switch...) neemt alle drie de
  soorten. Elk ander blok (een Crusher, een generator, een stroomkast, een lichtschakelaar...) neemt
  **alleen een stroomkabel**: zo'n blok krijgt nooit stroom via PoE. Over de netwerkkabel en de
  PoE-kabel lees je meer bij **Het netwerk** hieronder.
- **Stroom die loopt, zie je**: een apparaat dat stroom haalt, laat gele streepjes van de
  generator naar zich toe lopen, over de kabels (aan of uit met G > Information > Power flow).
- **Shift + rechtsklik** met kabel in je hand op een kabel: oprapen. Een **schaar** (rechtsklik)
  knipt een kabel door; er valt een stukje uit. Een kabel in een muur moet je eerst vrijhakken.
- Oude kabelblokken (uit een oudere versie, en in de DLA Tower en de DLA-bunker) worden
  vanzelf zo'n getekende kabel.
- Een **zonnepaneel** werkt alleen overdag onder open hemel. Het is een schuin paneel op een
  paaltje (je loopt er gewoon overheen).
- Een **warmtegenerator** stookt brandstof, en haalt gratis warmte uit lava, magma of vuur om
  hem heen (hoe meer, hoe beter). Bij een lavameer hoef je er nooit meer naar om te kijken.
  Zijn voorkant (het rooster) wijst naar je toe als je hem neerzet; zolang hij warmte
  opwekt, gloeit het rooster oranje en geeft hij wat licht. In het scherm van een generator laad
  je niets op (sinds 6 november geen brilvakje meer): je ziet groot wat hij heeft en al maakte, en
  bij de warmtegenerator het vakje voor brandstof.
- Zonder stroom doen de laserpoort, de laserbrug, de holotafel en de koepel niets.
- Het **laadstation** laadt een bril die erin ligt uit het net, en vult daarna ook zijn eigen
  voorraad, maar alleen met wat over is: de generatoren houden altijd de helft achter voor de
  rest van het net.

### Rayshield
- **Persoonlijk schild** (G > Combat > Rayshield): vangt pijlen, vuurballen, explosies en lasers op. Elke
  treffer kost energie; batterij leeg = schild weg. Je ziet het (sinds 6 november): een zachtblauwe bol om je
  heen, ook voor anderen; hij flikkert als je batterij bijna leeg is.
- **Laserzender** (volledig blok met een lens aan de voorkant): een dun, doorzichtig energieveld
  met een zachte, wolkerige gloed waar af en toe op een willekeurige plek een klein kronkeltje
  energie oplicht, en waar niemand door komt. Het schuift uit de lens naar voren tot het eerste blok (of een tweede zender die
  terugkijkt), en bij het uitgaan weer terug de zender in, net als de ray shields uit Star Wars.
  Eén zender is genoeg. **Gewoon rechtsklikken doet niets**, zodat je met een kabelrol makkelijk
  een kabel tegen hem aan legt. **Sluipen + rechtsklik met een lege hand** opent zijn instelscherm,
  maar alleen voor wie hem neerzette, of wie vertrouwd is in de basis waar hij staat (de eigenaar
  van de beveiligingskern en zijn vertrouwde spelers). Een ander hoort "This laser
  emitter belongs to ...". In het scherm:
  - **Color**: blauw, cyaan, groen, geel, rood of paars.
  - **Signal**: *Normal* (redstone aan = laser aan) of *Inverted* (redstone aan = laser uit; zonder
    redstone staat hij dan aan, en kost hij dus ook altijd stroom).
  - **Wall**: *Vertical* (staand, zoals altijd) of *Horizontal* (plat, als een vloertje: zet er
    drie op elkaar en je hebt drie laserstralen boven elkaar). Kijkt de zender omhoog of omlaag,
    dan staat de wand altijd rechtop en kies je *east-west* of *north-south*.

  Wat je kiest, geldt meteen voor de **hele laserpoort** (alle zenders die eraan vastzitten), en
  een zender die je ertegen zet, neemt die instellingen over. Een zender van vóór 13 oktober wordt
  van wie hem als eerste opent; in iemands basis, de DLA Tower of de DLA-bunker kan dat niet.
  Aan met redstone, en hij heeft **stroom** nodig (een beetje per seconde zolang de wand
  staat; om aan te gaan moet het net stroom hebben voor minstens 5 seconden). Zonder stroom
  blijft hij gewoon uit: je hoort één zacht klikje als je de redstone aanzet, en daarna wacht
  hij stil tot er weer stroom is (dan gaat hij vanzelf aan). Wil je hem met I.M.T
  schakelen, zet er dan een relais naast.
  **Zenders die tegen elkaar aan zitten, zijn één laserpoort**: redstone op één ervan zet ze
  allemaal aan, en ze geven de stroom van één kabel aan elkaar door. Zet er bijvoorbeeld drie
  op elkaar voor een wand van drie hoog, met één hendel.
  Een inbreker kan met de Bypass Kit de **draden doorknippen** (zie "Inbreken"): dan blijft de hele
  poort uit, en vonkt hij. Zijn instelscherm zegt dan rood **WIRES CUT**, en **Repair wires** zet de
  draden weer vast; dat kost een Computer Chip (in creative niets). De app Devices zegt dan "cut wires".
- **Laserbrug** (sinds 25 oktober; recept: een laserzender en een gladde stenen plaat): net als de
  laserzender, maar hij maakt een **vloer van licht** waar je overheen loopt, en hij doet geen pijn. Zet
  hem **in de rand van de vloer** met je gezicht naar het gat: de brug gaat de kant op waar jij keek
  (altijd opzij, nooit omhoog), tot 16 blokken of tot het eerste blok. De plaat ligt net onder de rand
  van het blok (even hoog als zielenzand), dus je loopt er zonder stapje op en af. Het is een plaat van
  licht met een fijn raster en een glans die eroverheen trekt, en een **fel randje** waar de brug ophoudt
  (opzij en aan het eind). Op de zender wijzen twee pijlpunten naar de kant van de brug.
  - **Iedereen** kan erop lopen: spelers, dieren en monsters. Wat erop valt, blijft liggen.
  - Aan met redstone (of *Inverted*), op **stroom** (een beetje per seconde zolang de brug er ligt),
    net als de laserzender. Gaat hij uit terwijl er iemand op staat, dan valt die: zo maak je een val.
  - **Zenders naast elkaar zijn één brug**: drie naast elkaar = een brug van drie breed, met één kabel
    en één hendel. Een brugzender aan de overkant die terugkijkt, sluit de brug af.
  - **Sluipen + rechtsklik met een lege hand** (voor wie hem neerzette of vertrouwd is in de basis): het
    scherm met **Color** en **Signal**, voor de hele brug.
  - Hij hoort **niet bij de beveiliging**: de schakelaar "Lasers" van je beveiligingskern laat bruggen
    met rust, en de Bypass Kit werkt er niet op.
  - Een brug loopt niet over een andere brug die dwars loopt: hij stopt ertegen.
- **Schildkoepel-generator** (blok, op stroom): een koepel om je basis. **Rechtsklik** opent
  zijn scherm: aan/uit, kleur, bereik (8 tot 32 blokken) en sterkte (1 tot 5). Groter en
  sterker kost meer stroom. Het is een hele bol, ook onder de generator (6 november): op een berg beschermt hij
  ook de helling eronder. De koepel houdt alles tegen wat niet van jou komt:
  pijlen en vuurballen, monsters en raiddrones (die worden naar buiten geduwd), laserschoten
  van raiddrones en andermans drones, en satellietaanvallen van anderen. Jouw eigen aanvallen
  gaan er gewoon doorheen, net als spelers en dieren. Elke treffer kost **schildkracht**; een
  sterkere koepel heeft er meer en laadt sneller bij. Is hij leeg, dan valt de koepel 10
  seconden weg. Aanzetten is een show: een straal omhoog, dan vouwt hij bovenin open en zakt
  als koepel naar beneden. De straal uit de generator blijft staan zolang de koepel aan is.

### Security door (de vault door)
- **Wat het is** (hoofdstuk 167 en 179): een beveiligingsdeur van 1x1 tot 20x20. Links en rechts van het gat staat een
  kolom deurblokken die naar elkaar kijken (tot 20 blokken uit elkaar); samen zijn ze één deur met één naam ("Security
  door 1"). Open, dicht, stroom en je diagrammen werken voor de hele deur: `on("Security door 1")`. Zonder stroom sluit
  hij zichzelf.
- **Het geluid** (hoofdstuk 182, 22 december): de deur heeft een eigen sleepgeluid, geen ijzeren-deur-klik meer. Bij open
  hoor je een lage motor en metaal dat schuurt, en een zware klonk als de bladen in de zijkanten zitten. Bij dicht is
  het dezelfde beweging, met aan het eind de klonk en een tweede, hogere klik van de grendels. Beide duren 1,5 seconde,
  zo lang als het schuiven (`[power] vaultDoorSlideTicks` = 30). Het komt uit `vault_door_open.ogg` en
  `vault_door_close.ogg`; het ondertitel-record heet "Vault door slides open" / "slides shut and locks".
- **Zelf aanpassen**: de geluiden zijn gemaakt met `py -3.12 tools/generate_sounds.py vault_door_open vault_door_close`
  (altijd met namen; een volledige run codeert alle geluiden opnieuw).

### Illusies (cloakingdrones)
Een onzichtbare drone projecteert een beeld in een bol van 16 blokken. Alles is **nep**: in de
wereld verandert niets.
- **Valse muur** — van het blok dat je in je hand houdt.
- **Nep-leger** — van het spawn-ei dat je in je hand houdt. Ze lopen op de dichtstbijzijnde
  andere speler af, gaan om hem heen staan en slaan, maar zonder schade: zo leid je iemand af.
- **Onzichtbaar veld** — alles in het veld wordt niet meer getekend.

Een muur of leger **richt je eerst**: een drone vliegt van je weg en jij kijkt door hem heen
(WASD, spatie en shift om te vliegen). Waar je naar kijkt, zie je de illusie als voorvertoning
in een blauw kader; de muur draait mee zodat hij dwars op je kijkrichting staat.
**Linkermuisknop** zet hem neer, **rechtermuisknop** annuleert (de drone gaat terug).

Zwakke plekken (net als in de film): waar de velden van twee verschillende spelers overlappen
gaat het beeld **flikkeren** (je eigen illusies storen elkaar niet),
de drone blijft raakbaar (neerhalen = beeld weg), hij verraadt zich met vonkjes en een zacht
zoempje, en met de **Illusion Jammer** (item, heette vroeger E.M.P.-zender) leg je alle illusies binnen 24
blokken 30 seconden plat.

### Raiddrones
Wie de I.M.T-bril draagt, valt op. Af en toe komt er een golf **raiddrones** op je af:
donker, met oranje lampjes, en niet van jou. Ze duiken uit de lucht, cirkelen om je heen en
schieten. Verstop je je achter een muur, dan komen ze dichterbij en breken ze zich een weg naar
binnen.

Sinds 6 november begint een raid altijd **buiten een basis**: een beveiligingskern met haar zone (zonder zone:
16 blokken rondom de kern) telt als basis, en de drones komen minstens 12 blokken daarbuiten aan
(`baseMargin` en `baseSize` onder `[raids]`); ze onthouden wie ze kwamen halen. Zit je in een **beschermde
zone**, dan breken ze die niet zomaar: op een blok van de zone gooien ze een **sticky frag** (het alarm van de
zone gaat af), en op je torentjes en laserzenders **EMP-granaten** zodra ze er vrij zicht op hebben
(`breachInterval`, `empInterval`, `deviceReach`).

Sinds 10 november (playtest) zijn ze minder vervelend. Ze schieten tot **12 blokken** ver (was 18) en merken een
speler op tot **24 blokken** (was 48), onder `[raids]` als `shootRange` en `spotRange` (nieuwe namen, zodat ook een
bestaand configbestand de nieuwe getallen krijgt). En **ga je dood, dan is de raid voorbij**: elke raiddrone die voor
jou kwam of op jou schoot, stijgt op, vliegt de lucht in en is weg (zonder buit of ervaring; die krijg je alleen als je
hem neerschiet). In de chat staat "The raid drones got what they came for and are pulling out", en je kunt je lichaam
gewoon gaan halen. Drones die voor een andere speler kwamen en op die ander mikten, blijven voor die ander.

- **Raids aan of uit per wereld**: `/gamerule imttechRaidDrones false`. Dan komt er geen golf meer (niet vanzelf, niet
  bij de toren, niet bij een wrak), en raiddrones die al vliegen, stijgen op en vertrekken. Met `true` weer aan; de klok
  begint dan opnieuw, dus er komt niet meteen een golf. (`rules.raidsEnabled` in de config zet ze voor elke wereld uit.)

- **Vanzelf**: standaard elke 20 tot 45 minuten, zolang je de bril op hebt.
- **Omdat je erom vroeg**: sloop je in een DLA Tower, dan trek je aandacht. Doe je dat te
  vaak, dan komen ze meteen (bij het eerste blok krijg je een waarschuwing).
- **Bij een wrak**: het wrak van een neergestorte satelliet zendt nog, en zij luisteren mee.
  Kom je er met de bril, dan duiken ze meteen naar beneden (hooguit eens per 10 minuten).

### Neergestorte satellieten
Hier en daar is een oude DLA-satelliet uit zijn baan gevallen: een krater van zo'n 25
blokken breed met verschroeide grond, opgeworpen aarde op de rand en aan één kant de voor
waar hij binnenkwam. Je vindt ze in vlaktes, woestijnen, savannes, badlands, bossen, taiga's
en sneeuwvlaktes; de rook van de smeulende brokstukken zie je van ver. In het midden ligt de
romp (opengescheurd, de reactor gloeit nog), een zonnepaneel dat schuin omhoog steekt en de
schotel op de helling. In de romp staat de **zwarte doos**: een kist met wat je voor de
satelliet-upgrades nodig hebt (netherite, diamanten, goud, computerchips, soms een upgrade of
een drone). In de kratten eromheen liggen brokstukken. Maar het wrak wordt bewaakt (zie Raiddrones).
- **Blokken slopen uitzetten**: `/gamerule imttechRaidGriefing false`. Dan kunnen ze nog wel
  schieten, maar laten ze je muren heel.
- **Instellen** in `config/imttech.toml`: aan/uit met `rules.raidsEnabled`, en onder `[raids]`
  `minMinutes`, `maxMinutes` en `size` (hoeveel drones per golf, standaard 4). Zie ook hoofdstuk 6.

### DLA-soldaten
DLA wil I.M.T-tech. Hun soldaten dragen een zwart tactisch pak met een vest vol magazijntasjes, een radio
op de rug, een rode bril met vizier en het rode embleem op borst en helm. Sinds 6 november dragen ze de wapens
van de mod: een **Glock 19** (echte kogels, met een vliegtijd en hulzen), een **laser rifle** of een **laser
pistol** (dezelfde stralen als die van jou; een rayshield houdt ze tegen), en sinds versie 2.8 ook een **MP5**, een
**AK-47**, soms een **AWP** (een sluipschutter) of een **Remington 870** (zie "DLA-soldaten met de nieuwe
wapens" bij de vuurwapens). Een deel heeft
ook **granaten** bij zich: verstop je je vlakbij achter een muur, dan gooit hij er een frag of een EMP
overheen; op een drone gooit hij een EMP. Ze schieten ook op je drones. Ze bewaken de DLA's
Industries-bunker (zie hieronder) en sinds 6 november ook de DLA Tower uit kamers.

Ze vechten als **ploeg**: ziet één soldaat je, dan weten de soldaten in de buurt het ook. Ze
verdelen zich rondom je (omsingelen), stappen tijdens het schieten opzij en lopen achteruit als
je te dichtbij komt. Verstop je je achter een muur, dan zoeken ze een plek om de muur heen van
waaruit ze je wel zien; zit je binnen, dan zoeken ze een weg naar binnen, en **deuren doen ze
gewoon open**.

**Bewakers zoals in Hitman** (7 november). Een soldaat ziet je niet meteen: hij kijkt in een kegel voor zich uit
(140 graden, 28 blokken, niet door muren of rook) en een **meter** loopt vol zolang je in beeld staat: in een
seconde vlak voor hem, in acht aan de rand; **sluipen** half zo snel, rennen sneller, in zijn ooghoek half. Op je
scherm (ook **zonder bril**) zie je dat als een klein **oog** dat volloopt (wit, oranje, rood), boven zijn hoofd als
een **?** of een **!**. Halfvol wordt hij achterdochtig en komt hij kijken; vol heeft hij je. Rustig loopt elke
bewaker in de bunker zijn **route** (per kamer getekend, door de hal en de kamers ernaast; een bunker heeft er
ongeveer half zo veel als vroeger), en hij **hoort** je: schoten (de Glock door de hele bunker, een laserpistool
twaalf blokken), ontploffingen, blokken kapotslaan, rennen, deuren en vallen; door een muur maar half zo ver.
Lopen en sluipen zijn stil. Wie je als eerste ziet, **roept via de radio**: een seconde om hem te pakken, drie
om het gesprek af te maken. Stop je hem binnen die seconde, dan hoorde niemand iets; daarna worden zijn maten
achterdochtig, komen ze langzaam kijken en hoor jij "[Radio] BB-2358, come in". Maakt hij het af ("Contact!"),
dan weet de hele bunker het, komt na tien seconden een **team van vier** door de ingang (hooguit twee teams per
alarm) en zijn ze vijf minuten extra scherp. Raakt hij je kwijt, dan zoekt hij twee minuten rond je laatste plek
en gaat hij terug naar zijn route. Is het alarm voorbij ("stand down"), dan loopt het team weer naar buiten.
**Sluipaanval**: sta je met een **zwaard** achter een bewaker die je niet ziet, dan staat er "Takedown" onder je
vizier. Een klik en je grijpt hem: twee seconden worstelt hij (je staat zolang stil en een balkje loopt vol), dan
wordt hij slap, zakt door zijn knieën en valt achterover, zonder dat de anderen iets horen. Laat je hem los, dan
komt hij los en heeft hij je. Kijkt hij naar je, of vecht hij al, dan is het een gewone slag. Alle getallen staan in `config/imttech.toml` onder `[guards]`.

- Versla je er een, dan blijft zijn **lichaam** liggen (vijf minuten), met zijn buit erin: soms een
  **DLA-onderdeel**, soms zijn wapen, bij een bewaker zijn keycard. Rechtsklik: doorzoeken; sneak + rechtsklik:
  meeslepen en verstoppen, want wie een lichaam ziet (ook een geboeide soldaat of een gevloerde robot) roept
  versterking ("Man down!"). Dat onderdeel heb je nodig voor de nieuwste tech: het raketpakket (zie Het harnas)
  en de torentjes (zie Torentjes).
- In een **DLA Tower** uit kamers staan **bewakers** (in de lobby en voor de generatorkamer) met
  een **staff-keycard** van die toren op zak: die valt als je ze verslaat, en opent de poort van de
  generatorkamer (zie "Torens en bunkers uit kamers"). De rest van de toren bewaken DLA's robots en drones.
- Zelf oproepen om te oefenen: het **DLA Soldier Spawn Egg** in de I.M.T Technology-tab.

### Torentjes
Een **Rocket Turret** verdedigt je basis. Craft hem met een **DLA-onderdeel** in het midden,
twee computerchips ernaast, een dispenser erboven, een observer eronder en ijzer in de hoeken.
Zet hem neer: hij is van jou. De kop kijkt rustig rond; komt er een monster (ook raiddrones en
DLA-soldaten) binnen zicht, dan draait hij erheen en blijft hij erop schieten tot het neer is.

- **Stroom**: elk torentje heeft stroom van het net nodig. Sluit hem aan met een stroomkabel op
  een zonnepaneel of warmtegenerator (of zet die er direct tegenaan). Zonder stroom doet hij
  niets en hangt de loop omlaag (rechtsklik zegt dan "OFF (no power)").
- **Laser**: tot 16 blokken, 4 schade per seconde. Elk schot kost 60 stroom. Eén zonnepaneel
  houdt één torentje makkelijk bij.
- **Raketten**: klik rechts met **Rocket Ammo** (4 stuks uit een ijzerklompje-kruis met buskruit
  en redstone) of zet er een trechter boven. Dan gaat er om de 2,5 seconde ook een raket in een
  boogje op af, tot 24 blokken ver (20 stroom per raket). Er passen 64 in.
- **Op wie**: monsters. Spelers alleen als PvP aan staat, en nooit jij of je vrienden uit Access. Dieren,
  dorpelingen, je huisdieren en I.M.T-drones laat hij met rust. Wat hij neerhaalt telt
  als jouw buit.
- **Uitzetten**: een redstone-signaal (een hendel, of een I.M.T-relais ernaast) zet hem
  uit; de loop hangt dan omlaag. I.M.T kan hem ook zelf schakelen: hij staat in je
  redstone-lijst (G > Tech) onder **Turrets**, en werkt ook met je stem.
- **Hoe staat hij ervoor?** Klik rechts met een lege hand: aan/uit, stroom en raketten. Met
  shift haal je de raketten eruit.

Er zijn twee soorten torentjes (6 november): de **Rocket Turret** hierboven, en de **Laser Turret** (wit met
rood; heette eerst Security Turret). Je maakt hem zoals de Rocket Turret, met **glowstone** in plaats van de dispenser
(sinds hoofdstuk 140; eerst kon je hem niet maken). Een Laser Turret hoort via zijn **netwerkkabel** bij een
**beveiligingskern** en schiet op wie die kern een indringer noemt: in de DLA Tower en de
DLA-bunker is dat iedereen (de kern is van niemand; hack hem, dan bewaken ze de boel voor jou),
bij jou wat je in de app Access instelt. De bunker heeft daarvoor een eigen kern bij de reactor. Het oude
DLA-torentje van de bunker bestaat niet meer; staat er nog een in een oude wereld, dan gedraagt hij zich als
een Laser Turret. Een Laser Turret die je weghakt, krijg je terug (ook een van de toren of de bunker; eerst gaf hij
wat ijzer en soms een chip); alleen dat oude DLA-torentje geeft nog ijzer en soms een DLA-onderdeel.

### De stroomkast
Een **Power Cabinet** (ijzer, twee hendels, een computerchip en twee stroomkabel) is een punt waar
kabels van alle kanten samenkomen, met achter het deurtje **een schakelaar per kant** (voor,
achter, links, rechts, boven, onder). Alles wat aan de kanten hangt die aan staan, zit aan elkaar
vast; zet je een kant uit, dan krijgt wat daar aan hangt geen stroom meer uit de kast.
Bijvoorbeeld: generatoren aan de achterkant, torentjes links, lasers rechts.
- **Rechtsklik** opent het deurtje (iedereen die ervoor staat, kan schakelen). Per kant zie je
  een lampje, of er iets aan hangt ("wired"), en de schakelaar.
- **Link to I.M.T** (alleen de eigenaar: wie hem neerzette, of in een DLA Tower wie de
  toren hackte) zet de zes schakelaars in je redstone-lijst (G > Tech), onder **Power
  cabinets**, zodat je ze op afstand of met je stem schakelt ("turn off cabinet 1 left").
- In de DLA Tower en de DLA-bunker staat er een op een goed bewaakte plek.

### Het netwerk: netwerkkabels, PoE, de switch, knoppen en hendels
Je beveiliging is echt bekabeld. Een **Network Cable** (wit; koperdraad, een stroomkabel en plastic geven er 4)
loopt van de desktop (de **Security Core**) naar elk beveiligingsapparaat: keycardlezer, codepaneel,
camera, Speaker, beveiligingstorentje, serverrek, laserpoort en laserbrug. Pas dan staat het apparaat in de
app **Devices** van de desktop, en hoort het bij die kern. Zonder kabel naar elk apparaat kan ook: met
een **Router** (zie hieronder).
- Je **tekent** hem net als een stroomkabel (rechtermuisknop ingedrukt), en hij zit net zo vast:
  netwerkkabels naast elkaar (niet aan een stroom- of PoE-kabel), en een apparaat naast een kabel. Een apparaat dat direct tegen de kern staat,
  heeft geen kabel nodig. Serverracks, laserzenders en brugzenders geven het netwerk door aan wie
  ertegenaan staat (een kast vol racks of een hele laserpoort heeft genoeg aan één kabel).
- **Zonder netwerkkabel doet een beveiligingsapparaat niets**: een lezer of paneel geeft een rood
  lampje ("Not connected: no network cable to the desktop of a security core."), een camera geeft
  geen beeld, een beveiligingstorentje schiet niet, een serverrek draait niet mee. Laserpoorten, de
  laserbrug en je eigen raketturretje werken wel los, gewoon op stroom: de kabel is daar alleen voor
  de desktop (de lijst in Devices, de schakelaar Lasers).
- **Stroom**: een lezer, een paneel, een knop en een hendel gebruiken een klein beetje stroom (een
  stroomkabel ernaast, een generator ertegen, of een PoE-kabel). Zonder stroom doen ze niets en zegt
  Devices "no power".
- Raakt een net twee kernen, dan hoort een apparaat bij de dichtstbijzijnde langs de kabel. Knip je
  een kabel door (met een schaar), dan valt alles erachter uit. In een EMP-puls geeft een open kabel
  even niets door.
- **PoE Cable** (groen; een stroomkabel, een netwerkkabel en plastic geven er 2): stroom en
  netwerk in één kabel. Hang één stroomkabel (of een generator) aan de kern: dan voedt de kern al zijn
  PoE-kabels, en een camera aan een PoE-kabel heeft beeld zonder eigen stroomkabel. Een PoE-kabel
  sluit alleen op netwerkapparaten aan: een generator ertegen voedt hem niet, en een Crusher of een
  ander blok zonder netwerk haalt er geen stroom uit.
- **Een lange kabel mag.** De kern zoekt zijn net tot 8192 stukjes kabel ver (alle takken samen), en de stroom gaat even
  ver mee, over een PoE-kabel en over een gewone stroomkabel (sinds hoofdstuk 124; vroeger hield de stroom na 512 stukjes
  op, en stond een camera aan een lange PoE-kabel wel in Devices, maar met "no power").
- **Network Switch** (ijzer, netwerkkabels, redstone en een Computer Chip): een punt waar netwerk- en
  PoE-kabels van alle zes kanten samenkomen, zoals de stroomkast. Achter het deurtje (rechtsklik) zet
  je **elke poort aan of uit**; een poort die uit staat, knipt de tak erachter af. De switch heeft
  zelf een beetje stroom nodig: zonder stroom gaat er geen netwerk door. PoE-stroom gaat wel door
  een switch, naar de PoE-poorten die aan staan. In Devices staat hij bij NETWORK SWITCHES: met
  **Ports** zet je zijn poorten ook op afstand om.
- **Network Button** en **Network Lever** (een stenen knop of een hendel, een Computer Chip en een
  netwerkkabel): aan de muur, op de vloer of aan het plafond, zoals een gewone knop of hendel, maar
  **zonder redstone**: ze starten je diagram op de server. `when button("Doorbell"):` als iemand op
  de knop drukt, en `when lever("Night mode"):` als iemand de hendel omzet, met `lever.on` (staat hij
  nu aan?). `player.name` zegt wie het deed, en `is_on("Night mode")` leest de hendel altijd, ook in
  een andere trigger. Ze heten "Button 1" en "Lever 1"; een andere naam geef je met **sneak +
  rechtsklik met een lege hand**, of in Devices (BUTTONS, LEVERS).
- **Wat je ziet lopen**: een kaart, een code, een knop of een hendel stuurt een **helder vakje** over
  de kabel naar de kern (wit over een netwerkkabel, groen over een PoE-kabel), en het antwoord
  (`accept()`, `deny()`) loopt terug. Aan of uit met **G > Information > Cable signals**.
- In de **DLA Tower** loopt naast elke stroomkabel in de muren een netwerkkabel: knip
  er een door en wat erachter zit, valt uit.
- **Een oude wereld?** Daar hangen je apparaten nog nergens aan. Leg de kabels, of zet in
  `config/imttech.toml` onder `[network]` `required = false`: dan horen apparaten zoals vroeger bij de
  kern in wiens gebied ze staan, en hebben lezers en panelen geen stroom nodig. Onder `[network]`
  staan ook `signalRange` (hoe ver weg je de vakjes en streepjes ziet) en `flowSeconds`.

### De Router: het netwerk zonder kabel naar elk apparaat (sinds 14 november)
Een **Router** (een ender pearl, twee ijzer, een Computer Chip, twee redstone en een netwerkkabel) is een plat
zwart kastje met twee antennes. Hij hangt zelf aan het netwerk, en geeft dat **draadloos** door aan de
apparaten om hem heen: relais, camera's, lezers, panelen, laserpoorten, torentjes, serverracks... Die
hebben dan **geen netwerkkabel** meer nodig.
- **Aansluiten**: een netwerk- of PoE-kabel van je kern (of van een switch) naar de router. Staat hij binnen
  bereik van je kern of van een andere router en heeft hij geen kabel, dan verbindt hij daar zelf draadloos
  mee.
- **Bereik**: 32 blokken in een rechte lijn, ook door muren (`[network] routerRange`).
- **Tien plekken**: één router heeft hooguit 10 verbindingen (`[network] routerDevices`). Een verbinding
  met een **andere router** telt als één ervan, bij allebei: zo is het "één router + negen andere
  apparaten". Met een router aan een router kom je verder dan 32 blokken, of aan meer dan tien apparaten.
  Iets dat het netwerk zelf doorgeeft (een laserpoort van vier zenders, een kast vol serverracks, een
  schermmuur) kost maar één plek: de rest hangt eraan vast.
- **Eén router per apparaat**: een apparaat hangt aan hooguit één router. Alleen de **Security Core** mag
  aan meer routers tegelijk hangen (bij elke router kost hij één plek): zet je twee routers zonder kabel
  bij je kern, dan krijgen ze allebei hun netwerk van de kern.
- **Vanzelf**: zet je een netwerkapparaat neer dat nog nergens aan hangt, dan gaat het aan de
  dichtstbijzijnde router met een vrije plek die van jou is (of van je basis), en zie je even een rij
  lichtjes van het apparaat naar de router. Zet je een router neer, dan pakt hij de losse apparaten in
  zijn buurt die van jou zijn, de dichtste eerst. Is hij vol, dan lees je dat: zet er dan een router bij.
- **Zijn scherm** (rechtsklik): bovenaan of hij stroom heeft (**online**) en of er een Security Core in
  zijn netwerk zit; onder **LINKED** wat eraan hangt (met de afstand en **Unlink**), onder **IN RANGE**
  wat er binnen bereik staat, er niet aan hangt en van jou is (met **Link**; een apparaat dat aan een
  andere router hangt, verhuist dan). Klik op een regel en er loopt een rij lichtjes van dat apparaat
  naar de router: zo zie je welk het is.
- **Van wie**: het scherm krijgt alleen wie de router neerzette, of wie vertrouwd is in de basis waar
  hij staat; een ander leest van wie hij is. En je verbindt alleen apparaten die je zelf mag instellen:
  die van jou, of die in een basis waar je vertrouwd bent. De apparaten van een ander staan dus niet in
  je lijst, ook niet als ze binnen bereik staan: zo hangt niemand jouw camera of je torentje aan zijn
  router, en vindt niemand je basis met het scherm van zijn eigen router.
- **Stroom**: een router heeft **geen stroom** nodig (hoofdstuk 139, jouw wens: "het werkt op een infinite
  batterij"); eerst vroeg hij een beetje. Een Chest Sensor of een relais aan een router werkt dus zonder één
  stroomkabel. Wil je het oude gedrag, zet dan `[power] routerDraw` boven 0: dan geeft een router zonder stroom
  niets door. In een EMP-puls geeft hij nooit iets door; zijn lampjes zijn dan uit.
- **Stroom voor de apparaten zelf**: wat altijd al stroom nodig had (een camera, een lezer, een
  laserpoort) heeft dat nog steeds: de router vervangt alleen de netwerkkabel. Relais hebben geen stroom
  nodig.
- **Wat je ziet**: een kaart, een code of een knop op een apparaat aan een router stuurt een lichtblauw
  vakje **door de lucht** naar de router, en dan over de kabel naar de kern (G > Information > Cable
  signals).
- Een router krijgt een naam ("Router 1"; een andere naam geef je op een aambeeld) en breekt met een
  pickaxe; zijn naam gaat mee in het item. In de app Devices staat hij (nog) niet.

### Eén netwerk per kern: Forward en de Interdimensional Transmitter (sinds 21 november)
Jouw wens: "vanaf nu moet alles bij 1 netwerk horen, ben je niet verbonden met dat netwerk dan heb je die dingen niet".

- **Eén netwerk per kern**: elk apparaat (relais, lichtschakelaar, koepel, laserpoort en -brug, torentje, camera,
  speaker, de kanten van een stroomkast) hoort bij **één** kern: die aan het eind van zijn netwerkkabel, of zonder kabel
  die in wiens gebied het staat. Daar staan zijn **naam en groep** (de app **Groups**), voor iedereen op dat netwerk: je
  bril, je diagrammen en Devices gebruiken dezelfde namen. Zet je een apparaat neer, dan komt het in het netwerk van zijn
  kern ("Relay 3"); hangt het nog nergens aan, dan wacht het, en komt het erin zodra je het aansluit. Hoogstens 256
  apparaten per netwerk (`[relays] maxNetworkDevices`).
- **Je bril** ziet en schakelt alleen het netwerk van de kern waarmee hij verbonden is (G-menu, Systems, Datacenter). Wie
  het wachtwoord kent en zijn bril verbindt (een vriend), ziet en schakelt alles van dat netwerk.
- **Wie mag er iets in zetten**: de eigenaar van de kern, wie hij vertrouwt, en wie zijn bril ermee verbond. Een apparaat van
  een vreemde in het gebied of aan de kabel van je kern komt niet in je netwerk (bij het neerzetten hoort hij dat).
- **Forward** (een nieuwe app op de kern, ook met de laptop; niet op een Computer of telefoon): kies een apparaat, klik
  **Forward...**, en typ het **IP** van een **andere** kern en een **wachtwoord dat je voor deze forward kiest** (sinds
  1 december; 4 tot 8 tekens, a-z en 0-9; je ziet het terwijl je typt, want je moet het doorgeven). Ook de ingangen
  kunnen: keycardlezers, codepanelen, netwerkknoppen en -hendels, Auth Consoles. De forward staat dan klaar ("waiting for
  password") tot de andere kern hem aanneemt.
- **Een eigen wachtwoord per forward** (sinds 1 december, jouw melding: "als je een ip forward instelt heb je meteen ip en
  pasword van de core en kun je zo makkelijk inbreken"). Vroeger typte je hier het wachtwoord van de andere kern, en kon je
  daarmee ook bij hem inloggen. Nu wisselt niemand het wachtwoord van een kern uit: jij kiest een wachtwoord voor deze ene
  forward en geeft dat aan de ander. Je geeft zo toegang tot je voordeur, niet tot je hele basis. Het wachtwoord van je
  eigen kern mag je er niet voor nemen.
- **Op de kern die het krijgt**: in Forward, onder **Incoming**, klik **Accept...** en typ het wachtwoord van de forward. Dan
  werkt hij: de diagrammen van die kern schakelen het apparaat (`on("Vault door")`) en horen het (`when keycard`, `when
  button`...), en wie zijn bril met die kern verbond, ziet en schakelt het. De kern van het apparaat houdt het ook. Gaf
  iemand al zijn deuren hetzelfde wachtwoord, dan neem je ze in één keer aan. Wat nog wacht, laat de kern niet zien (alleen
  "2 forwards wait for a password"): een verkeerd getypt IP verklapt dus niet waar je deur staat. Een fout wachtwoord telt
  zoals bij de laptop. De kern moet zelf een wachtwoord hebben. Verder staat onder Incoming wat er binnenkomt en werkt
  (met **Refuse** om het te weigeren); in Groups geef je het een **bijnaam** en een groep van jouw netwerk; in Devices
  staat het onder **FORWARDED HERE**, met aan en uit.
- **Hoe lang**: zolang het **IP** van die andere kern klopt en hij het **wachtwoord houdt waarmee hij de forward aannam**
  (jouw antwoord: "Het blijft werken zolang het IP en wachtwoord juist blijven"). Is je kern gehackt, verander dan je
  wachtwoord en je IP: elke forward naar je kern stopt dan. Na een nieuw wachtwoord op je kern typ je bij Accept... het
  wachtwoord van elke forward opnieuw (wie je kern overnam, kent dat niet). Een ander wachtwoord voor de forward zelf:
  **Change...** op de kern van het apparaat. In Forward staat waarom een forward niet werkt ("waiting for password",
  "needs transmitters", ...). Een forward van vóór 1 december werkt door tot die andere kern een nieuw wachtwoord krijgt;
  daarna stel je hem opnieuw in.
- **Een ander IP**: op de desktop, **Settings**, de rij **IP**: typ een IP (vier getallen tot 255, zoals 10.4.7.21) of
  klik **Random**. Laptops en telefoons die op afstand binnen waren, liggen eruit, en wie je IP kende (een bril, een
  forward, een laptop), heeft het nieuwe nodig. **Keycards werken gewoon verder**: een kaart kent het verborgen vaste nummer
  van zijn kern, niet zijn IP. Ook een RC Car en een backup onthouden dat nummer.
- **De Interdimensional Transmitter** (een nieuw blok): nodig om naar een kern in een **andere dimensie** te forwarden, op
  het netwerk van **beide** kernen (aan een netwerkkabel van de kern, of zonder netwerkregel in zijn gebied). Hij gebruikt
  veel stroom: 2000 FE om de twee seconden (`[power] transmitterUpkeep`). Zolang hij stroom heeft, houdt hij zijn eigen stuk
  wereld en dat van zijn kern draaiend, ook als niemand in die dimensie is. Ook je bril heeft hem nodig, als je in een
  andere dimensie bent dan je kern. Zo laat een kern in de gewone wereld iets gebeuren in het End.
- **Een overname met de laptop**: de forwards van die kern blijven staan (de nieuwe eigenaar ziet ze in Forward), en wie
  verder nog op die kern zat, ligt eruit.
- **Oude werelden**: de lijst die je vroeger zelf had (je relais met hun namen en groepen), verhuist bij het inloggen naar
  het netwerk van de kern waar elk apparaat bij hoort. Een apparaat dat nog nergens aan hangt, verhuist zodra het kan.

### Bewakingscamera's: beeld zo ver als je kabel reikt
Een **Security Camera** hang je aan de muur, aan het plafond of op de vloer. Met een netwerkkabel naar de desktop van je kern
(of een PoE-kabel) en een beetje stroom staat hij in de app **Cameras**: een muur van live beeldjes, klik er een aan voor het
grote beeld, waar je hem draait en kantelt.
- **Zo ver als de kabel reikt.** Een camera aan het netwerk heeft altijd beeld, hoe ver je er ook vandaan bent: op de kern
  zelf, op een Computer, met de laptop van de andere kant van de wereld, of op een schermmuur. De server stuurt je spel de
  wereld rond de camera's die je bekijkt (de blokken, het licht, kisten en de koppen van torentjes, en wie er rondloopt), en je
  spel tekent het beeld daaruit. Dat werkt ook met **Sodium**. Een nieuw beeld staat even op **CONNECTING...** tot het eerste
  stukje wereld binnen is, en vult zich dan in een paar tellen.
- **Een lange kabel.** Zolang iemand je net gebruikt (de desktop open, of bij een schermmuur), en altijd als je kern een zone
  heeft, houdt de server de stukken wereld van je kabels geladen, zodat een camera aan het eind van een lange kabel erbij
  blijft horen, ook als daar niemand is. Daar tikt niets extra's: een boerderij ver weg gaat er niet van draaien, en dieren
  daar staan stil tot er iemand komt. Omdat blokken daar zelf niet tikken, kijkt je kern om de twee seconden voor ze of je
  camera's, torentjes, switches en routers daar stroom en netwerk hebben (hoofdstuk 124): zo staat een camera ver weg in
  Devices niet op "no power" als hij gewoon werkt.
- **Hoe ver hij kijkt**: `cameraFeedDistance` in `imttech-client.toml` (standaard 48 blokken), tot hooguit
  `cameraFeedMax` onder `[network]` in `config/imttech.toml` (64, de grens van de server).
- **Hoe wijd hij kijkt** (sinds 27 november): een camerabeeld is verder uitgezoomd dan vroeger: 90 graden van boven naar
  onder in plaats van 70 (`cameraFeedFov` in `imttech-client.toml`, 50 tot 110; wijder ziet meer, maar kost meer rekenwerk
  per beeld). In het **grote beeld** van de app Cameras zoom je met het **muiswiel**: omhoog is dichterbij (tot 3,7x),
  omlaag is wijder (tot 110 graden). Rechtsonder staat hoeveel (`zoom 1.0x` is zoals de beeldjes op de muur). Dat zoomen is
  alleen in je eigen spel, en elk beeld dat je opent, begint weer gewoon.
- **Een naam** ("Lobby") geef je in een aambeeld, op de desktop (Rename bij het grote beeld), of met **sneak + rechtsklik met
  een lege hand** op de camera, net als bij een keycardlezer. Dat mag wie hem neerzette en wie vertrouwd is in je basis
  (Access); een camera van vóór 12 november wordt van wie hem als eerste zo hernoemt (behalve in iemands basis). De naam staat
  bij zijn beeld en in je I.M.T-lijst: in een diagram zet je hem uit met `off("Lobby")`.
- Een **gewone rechtsklik** zegt hoe hij ervoor staat (stroom, en bij welk netwerk hij hoort).

### De schermmuur: je camera's op een echt scherm
De app Cameras laat je beelden zien op de desktop. Wil je ze aan de muur, bijvoorbeeld in je wachtkamer, dan bouw je een
**schermmuur** van **Camera Monitors** (4 ijzer, 3 zwarte glazen ruiten, een Computer Chip en redstone geven er 4).

- **Eén scherm.** Monitoren naast en op elkaar, die dezelfde kant op kijken, worden samen één scherm: 1 x 1, 2 x 1, 2 x 2 en
  zo voort, tot 8 x 6. Klik je op een muur, dan kijkt het scherm van die muur af. Het moet een **rechthoek** zijn: ontbreekt
  er een monitor of is het te groot, dan blijft alles zwart en zegt een rechtsklik wat er mis is.
- **Netwerk en stroom.** Net als een camera: een netwerkkabel naar de desktop van je kern, en stroom (`cameraMonitorUpkeep`
  onder `[power]`, per monitor). Monitoren geven allebei aan elkaar door, dus één kabel (of één PoE-kabel) aan één monitor is
  genoeg voor het hele scherm. Staat er nog niets op, dan is het donkerblauw met een klein camera-icoontje.
- **Instellen.** Rechtsklik op het scherm. Links zie je het hele scherm als rooster (één vak per monitor), rechts je camera's:
  je camerablokken, en je robots en drones met een Camera-module. **Kies een camera en sleep een vak** op het rooster: daar
  staat hij dan, zo groot als je sleepte (wat eronder lag, gaat weg). **Rechtsklik op een vak** haalt het weg, **Clear** alles.
  Je ziet het meteen, ook op het scherm zelf.
- **Wie.** Kijken mag iedereen die ervoor staat. Instellen mag wie alle monitoren van dit scherm neerzette of vertrouwd is in je
  basis (Access). Er kunnen alleen camera's op van de kern waar het scherm aan hangt.
- **Wat je ziet.** Elk vak is live, met de naam, een knipperend REC en scanlijnen. Staat een camera uit of heeft hij geen stroom:
  ruis met **NO SIGNAL**. Hoe ver de camera ook weg is, hij heeft beeld (zie hierboven). Een beeld wordt niet
  uitgerekt: wat niet in het vak past, wordt afgesneden, zoals op een tv. Een vak van 2 x 1 past het best.
- **Haal je een monitor weg,** dan is alleen het vak weg dat daar linksboven begon; de rest blijft staan. Zet je er monitoren bij,
  dan worden die nieuwe vakken leeg. Een EMP-puls legt het scherm even plat.
- Staat er een robot op het scherm en staat er iemand bij het scherm, dan zegt zijn `read(cameraPin)` dat er meegekeken wordt. In
  **Devices** staat elk scherm onder CAMERA WALLS. Hoe vaak een beeld ververst wordt, staat in `imttech-client.toml`
  (dezelfde instellingen als de app Cameras: `cameraFeedFps` en `cameraFeedBudgetMs`; meer beelden tegelijk kost meer van je
  grafische kaart).

### De Speaker: geluiden en zinnen voor je basis (sinds 16 november, vernieuwd 17 november)
De **Speaker** (eerst "Alarm Speaker") is een luidspreker voor je basis: een stalen kastje met een luidsprekerrooster en een
rood zwaailicht, aan de muur, aan het plafond of op de vloer. Hij speelt **je eigen geluiden** (een mp4, ook een filmpje
van je gsm, m4a, mov, aac, mp3, wav of ogg) en kan iets **zeggen met de stem van I.M.T**. Recept: 4 ijzer, een
redstone-lamp, een nootblok, 2 redstone en een netwerkkabel.

- **Aansluiten.** Net als een camera: een netwerkkabel of PoE-kabel naar de desktop van je Security Core (of draadloos via
  een Router), en een beetje stroom (`alarmSpeakerUpkeep` onder `[power]`; een PoE-kabel brengt die mee). Het kleine
  **groene lampje** brandt als hij klaar is. Gewoon rechtsklikken zegt hoe hij ervoor staat. Zonder kern, zonder stroom of
  in een EMP-puls blijft hij stil.
- **De geluiden staan in je kern**, niet op de speaker: open op de desktop **Files**, ga naar de map **sounds** (die maakt de
  kern zelf) en druk op
  **+Sound**. Dat opent het gewone "bestand openen"-venster van je computer; je kunt ook een bestand uit je Verkenner **op
  het Minecraft-venster slepen** terwijl Files vooraan staat. Je spel leest het in (de **eerste 30 seconden**, stilte
  vooraan telt niet mee, alles even hard) en stuurt het naar de server; daarna staat het in `sounds` met zijn lengte
  ("SOUND 6.0 s"). **Dubbelklik** laat het alleen jou horen. Je kunt een geluid hernoemen, verplaatsen en weggooien zoals
  elk bestand (een geluid kopiëren naar een SD-kaart kan niet: het geluid zelf staat bij de wereld). Eén soort bestand kan
  het spel niet lezen: een **mp3 met een lage snelheid** (22 kHz of minder); sla die op als 44,1 kHz, of gebruik mp4, m4a of
  wav.
- **Een diagram laat hem spelen** (vanzelf speelt hij nooit iets, ook niet als je kern alarm slaat):
  - `playsound("siren", "Speaker 1")` speelt het geluid `siren` uit `sounds` één keer op Speaker 1 (ook `"siren.mp4"`
    vindt het); `"all"` in plaats van een naam = alle speakers van je basis; `"default"` als geluid = de ingebouwde sirene.
  - `playtext("Alarm armed", "all")` laat hem een zin **zeggen met de stem van I.M.T**. Die stem maakt het spel van elke
    speler zelf: wie de stem heeft (G-menu, Systems), hoort de zin uit de speaker; wie hem niet heeft, ziet in de chat
    "Speaker 1: Alarm armed". Zolang hij praat, is zijn geluid even stil.
  - Je script **wacht niet**: in een lus zet je zelf een `wait(...)`. Een sirene die blijft loeien tot je het diagram
    uitzet:

    ```
    when keycard("Front door"):
        if not card.valid:
            playtext("Intruder at the front door", "all")
            while true:
                playsound("siren", "all")
                wait(6)
    ```

    Zet je het diagram uit, dan **stopt die lus meteen** (sinds 17 november; eerst maakte een uitgezet diagram nog af
    waar het mee bezig was). Hetzelfde geluid nog eens terwijl het speelt, verandert niets; een ander geluid vervangt het.
  - Namen mogen berekend zijn, net als overal: `playsound(f"siren{n}", f"Speaker {i}")` (een bestandsnaam heeft geen
    spaties).
  - Aan, uit en pulse (`on("Speaker 1")`) werken niet bij een speaker: hij is een luidspreker, geen schakelaar. Het logboek
    van je kern zegt dat dan ook.
- **Zijn scherm.** Sneak + rechtsklik met een lege hand (als jij hem neerzette of vertrouwd bent in de basis): zijn naam
  (die gebruik je in je diagrammen), **Volume**, tot hoe ver je hem hoort (standaard 32 blokken), en **Test** (5 seconden
  de ingebouwde sirene, zodat je hoort hoe ver hij reikt). In **Devices** staat hij onder SPEAKERS (playing, ready of no
  power), waar je hem ook hernoemt.
- **Wat de anderen horen.** De geluiden staan op de server (in de map van de wereld, `imttech_alarm_sounds`), en het spel van
  wie in de buurt komt, haalt een geluid daar op als een speaker het speelt: iedereen hoort het uit de richting van de
  speaker, zachter als hij verder weg staat. Wil je de geüploade geluiden van anderen niet horen: `customAlarmSounds = false`
  in `imttech-client.toml` (dan hoor je de ingebouwde sirene); de balk **I.M.T Technology** in Opties > Muziek & geluid
  zet speakers (en al het andere van de mod) zachter of uit.
- **Een speaker van vóór 17 november** met een eigen geluid: dat geluid staat nu in `sounds` van zijn kern (onder de naam
  van het bestand); het logboek van de kern zegt hoe het heet.
- **Afbreken** houdt zijn naam en zijn instellingen op het item.
- **Voor wie de server beheert** (`[alarms]` in `imttech.toml`): `uploadsAllowed` (uit = geen nieuwe uploads; wat al in
  Files staat, blijft spelen),
  `maxSoundSeconds` (30), `uploadCooldownSeconds` (5), `maxStoredSounds` (300) en `maxStorageMb` (200): daarboven verdwijnt
  het langst niet gebruikte geluid (eerst geluiden die geen geladen kern of speaker heeft). `maxRange` (64 blokken) is de
  grens in het scherm.

### Je desktop van overal (de laptop) en computers voor je basis
De **desktop** van je beveiliging (Security OS) opent met een rechtsklik met een lege hand op je
**Security Core**. Is de kern **niet van jou**, dan vraagt hij sinds 1 december zijn **wachtwoord** (jouw wens: "je moet
kunnen inloggen op een sec core ... als je het wachtwoord weet"): ken je het, dan kom je op de desktop, zolang je bij de
kern blijft. Een fout wachtwoord staat in het logboek, de eigenaar krijgt een alarm (ook als je met het goede inlogt), en
na 5 foute pogingen moet je even wachten. Wat alleen de eigenaar mag (valstrikken zien en zetten), mag je ook dan niet.
Heeft de kern geen wachtwoord, dan blijft het "ACCESS DENIED": dan moet je hem hacken. De kern moet **stroom** hebben: zonder stroom gaat de desktop niet open, langs geen enkele weg (de kern
zelf, een Computer, de laptop, de telefoon), en valt de stroom weg terwijl hij openstaat, dan gaat hij dicht. Daar hoef je
niet altijd bij te staan:

**De Hacking Laptop, van overal.** Rechtsklik met de laptop **in de lucht** (gewoon uit je
inventaris, je zet niets neer). Het scherm **SSH login** vraagt het **publieke IP** van de kern (dat staat in
de app **Status** op de desktop, bijvoorbeeld `10.42.7.13`) en zijn **wachtwoord** (je ziet
sterretjes). Het vak **Private IP** ertussen laat je leeg (dat is voor een Computer, zie hieronder). Klopt het, dan
opent de desktop met bovenaan **REMOTE SESSION**, en kun je alles wat je op de kern zelf kunt.
- Ook de eigenaar typt het wachtwoord. Een kern **zonder wachtwoord** laat niemand van ver binnen:
  zet er eerst een in de app **Settings**. Een kern **zonder stroom** antwoordt niet.
- **Apps installeren en verwijderen** (6 november): in **Settings** staat rechts "Apps on this desktop", een
  vinkje per app. Haal je er een weg, dan staat hij niet meer op het bureaublad van de kern (ook niet via de
  laptop); zet het vinkje terug en hij is er weer. Alleen de eigenaar, en Settings zelf blijft altijd.
- Het werkt in **dezelfde dimensie**: je basis in de overworld bereik je overal in de overworld,
  niet vanuit de Nether.
- De laptop onthoudt het **laatste IP** (ook in zijn tooltip), nooit het wachtwoord.
- Een **fout wachtwoord** staat in het logboek van de kern, en de eigenaar krijgt een I.M.T-alarm
  (ook als iemand anders met het goede wachtwoord inlogt). Na 5 foute pogingen moet je even wachten
  (`passwordAttempts` en `passwordLockoutMillis` onder `[security]`).
- De verbinding valt weg als je de laptop niet meer bij je hebt, van dimensie wisselt, de kern geen
  stroom meer heeft of iemand het wachtwoord verandert. In de app **Cameras** heb je beeld van al je
  camera's, ook als je zelf ver weg bent: de server stuurt de wereld eromheen.
- Hacken werkt zoals altijd: klik met de laptop op een kern die niet van jou is.
- **Ook op een Computer, op afstand** (sinds 1 december, jouw wens: "dit moet ook kunnen voor een pc"). Elke computer
  heeft een eigen **private IP** (jouw antwoord: "elke pc krijgt zijn eigen IP"): het begint met **192.168**, zodat je ziet
  dat het een apparaat is en geen kern (zie hoofdstuk 147 in PLAN: het publieke IP is van de kern, een apparaat heeft een
  private IP). Je vindt het in de app **Computers** (rechts naast "Working") en bij een rechtsklik op de kast. Typ in het
  scherm SSH login drie dingen (jouw wens: "dat je het public ip van de core moet gebruiken + private + password van die
  desktop"): het **publieke IP van de kern**, het **private IP van de computer** en de **code van de computer**. Je krijgt
  de desktop van die computer (bovenaan "REMOTE SESSION: COMPUTER Reception"), met alleen de apps die de kern daar toestaat. Zo
  geef je iemand het IP van je kern, het private IP en de code van de pc in je receptie, en niet je hele basis.
  De computer moet op het netwerk van **die** kern hangen, een code hebben (zonder code laat hij niemand van ver binnen,
  ook jou niet), werken (netwerk en stroom) en ingesteld zijn. Zolang je verbonden bent, blijft zijn stuk wereld geladen.
  Een foute code staat in het logboek van de kern en telt als een fout wachtwoord. Geen kern kan het IP van een pc nemen;
  hak je de pc weg, dan is zijn IP weer vrij.

**Een Computer met een Monitor**, bijvoorbeeld in de receptie van je basis, om de camera's te
bekijken of te zien wie er waar binnenkwam.
1. **Bouwen**: een **Computer** (6 ijzer, een Computer Chip, redstone en een netwerkkabel) en een
   **Monitor** (4 ijzer, een zwarte glazen ruit, glowstone en 3 stenen knopjes). Zet de monitor
   **tegen de computer** (aan een kant of erop; een computer mag meer monitoren hebben).
2. **Aansluiten**: een **netwerkkabel** (of PoE-kabel) van de computer naar de kern, en een beetje
   **stroom** (`computerUpkeep` onder `[power]`; een stroomkabel, een generator ertegen of PoE). Werkt
   hij, dan brandt de ring rond de aan-knop en licht het scherm van de monitor op. Rechtsklik op de
   kast zegt hoe hij ervoor staat ("No network...", "no power...").
3. **Instellen** op de kern (of met de laptop), in de app **Computers**: links je computers, rechts
   de gekozen computer.
   - **Rename**: zijn naam ("Reception").
   - **Who**: wie hem mag gebruiken: **Everyone** (iedereen die ervoor staat), **Trusted** (jij en
     je vertrouwde spelers uit Access; zo begint een nieuwe computer) of **Keycard group**
     (wie een geldige keycard van dit netwerk uit die groep bij zich heeft; kies de groep met < en >).
     De eigenaar mag er altijd op. Dit telt alleen voor een computer **zonder code**.
   - **Code**: een eigen code (4-8 tekens, a-z en 0-9), of geen. De eigenaar hoeft hem niet te typen. **Met een code
     beslist de code** (sinds 1 december, jouw wens: "je moet kunnen inloggen op een pc met enkel wachtwoord zonder
     trusted te moeten zijn"): iedereen mag hem proberen, en wie hem kent, komt erop, ook als hij niet bij "Who" hoort
     (in de app staat er dan "anyone with the code gets in" achter). Eerst moest je de code kennen én vertrouwd zijn. De
     code mag niet het wachtwoord van de kern zijn: je geeft hem aan anderen. Met het IP van de kern, het private IP van
     de computer en zijn code log je ook op afstand in (zie hierboven bij de laptop).
   - **APPS**: per app **Off** (staat er niet op), **View** (alleen kijken) of **Use** (ook
     bedienen). Status, Logs en Monitor hebben geen knoppen: die zijn Off of View. Een bestand lees je
     in Notes: met alleen Files zie je de mappen, met Notes erbij open je ook de bestanden. Settings
     (het wachtwoord van de kern), Groups (je eigen relais) en Computers kunnen nooit op een computer.
4. **Gebruiken**: **rechtsklik op de monitor**. Bovenaan staat **COMPUTER: Reception**, en je ziet
   alleen de apps die je koos; de server stuurt de computer ook niets van de andere apps. Een app op
   View heeft "view only" in zijn titel: in **Cameras** zie je de beelden zonder pijltjes of Rename,
   in **Devices** de toestand zonder knoppen. Een nieuwe computer zonder apps zegt "Not set up yet".
   De computer onthoudt zijn eigen vensters. Loop je meer dan 8 blokken weg, dan gaat hij dicht.

**Wie kwam er binnen?** In de app **Logs** staat bovenaan **Show: all**. Klik erop voor **Show:
entries**: dan zie je alleen welke kaart er bij welke keycardlezer gebruikt werd (niet wie: een lezer weet
dat niet, zie **Keycards** hieronder), wie welk codepaneel, welke knop of hendel gebruikte, en wie waar
inlogde ("Lotte logged in at Reception"). Logs is een **tabel** (sinds 27 november): links onder **TIME** de echte
datum en tijd waarop het gebeurde (`19/11/26 - 22:18`: de klok van de server, getoond in de tijdzone van je eigen pc),
rechts onder **EVENT** wat er gebeurde; een lange regel breekt af binnen het venster. Met de knop **Sort** kies je de
volgorde: de oudste bovenaan (zoals het was), de nieuwste bovenaan, per **apparaat**, of per **groep van de keycard**
(dan staat er een kopje boven elk stuk, zoals `Lab door (3)`). In het **zoekvak** rechts typ je (een stuk van) de naam
van een apparaat, en je ziet alleen zijn regels; Esc of de x maakt het weer leeg. Een regel van voor deze versie heeft
geen echte tijd: daar staan streepjes. Markeert een diagram regels (zie `when logged:` bij **De server**), dan zijn die rood,
met de reden ervoor ("[Wrong password] ..."), en de knop **Flagged** ernaast (met hoeveel het er zijn) toont alleen
die regels.

### De I.M.T Phone: je kern in je zak
De **I.M.T Phone** (een zwart glaspaneel, een computerchip en een ijzerstaaf) is de laptop in het klein:

- **Rechtsklik** de eerste keer: het scherm *connect to a system* vraagt het **IP en het wachtwoord** van je
  kern (zoals de laptop; het IP staat in Status, het wachtwoord zet je in Settings). Dan kies je een **PIN**
  van vier cijfers. De telefoon hangt vanaf dan aan die kern.
- Elke keer dat je hem opent, vraagt hij je **PIN**. Drie keer fout (`phonePinAttempts`) en hij zit een
  minuut op slot (`phonePinLockSeconds`); de eigenaar hoort dat meteen. De PIN staat niet op de telefoon
  maar bij de kern: wie je telefoon steelt, haalt hem er niet uit.
- De desktop van de telefoon (bovenaan **I.M.T PHONE**) heeft alleen **Status** (met de autorisatiecode),
  **Logs**, **Cameras**, **Devices**, **Requests** (toegangsverzoeken accepteren of weigeren, waar je ook
  bent) en **Messages**: wat I.M.T je zei (`say(...)` uit je diagrammen, alarmen, wie toegang vroeg, wie
  inlogde), en onderaan een bericht sturen aan een speler (leeg = iedereen met I.M.T), zonder bril.
- Hij werkt waar je ook bent in dezelfde dimensie, zolang de kern stroom heeft en de telefoon in je rugzak
  zit. Haal je hem weg, dan gaat de desktop dicht.
- **Gestolen?** Op de desktop van de kern (of met de laptop) staat in **Access** elke telefoon die aan de kern
  hangt, met **Block**: een geblokkeerde telefoon gaat meteen dicht en opent niet meer, tot je hem weer
  vrijgeeft. Messages staat ook op de gewone desktop.

### De SD-kaart: programma's en bestanden doorgeven of verkopen (sinds 16 november)
Heb je een goed programma gemaakt (een RC program dat netjes mijnt, een robot die patrouilleert, een slim diagram) en wil
je het aan een vriend geven of verkopen? Zet het op een **SD-kaart**. Er zijn drie maten: **8 GB** (4 programma's en 8
bestanden), **32 GB** (16 en 32) en **128 GB** (64 en 128). Recepten (zonder vorm): een computerchip, plastic en een
koperdraad (8 GB); twee chips, plastic en een goudstaaf (32 GB); drie chips, plastic en een diamant (128 GB). Een naam
geef je de kaart in een aambeeld.

- **Erin en eruit.** Rechtsklik met de kaart op je **Security Core** of op een **Computer** (de kast): hij schuift erin, en
  je ziet een kaartje in de gleuf zitten. **Sneak met een lege hand** op het blok haalt hem eruit (in je hand). In een kern
  steken de eigenaar en wie hij vertrouwt (Access, zijn team) een kaart; in een computer iedereen die die computer mag
  gebruiken. Eruit halen mag wie hem erin stak, en de eigenaar en wie hij vertrouwt. Breekt het blok, dan valt de kaart
  eruit (een weggehakte kern neemt hem niet mee).
- **In Logic.** Zit er een kaart in, dan staat onder je programma's **SD** met wat erop staat. Klik op **SD**: de pagina van
  de kaart, met al je programma's en per programma **Copy** (open: wie het krijgt, kan de code lezen en veranderen) of
  **Copy locked** (op slot). Staat er al een programma met die naam op de kaart, dan wordt het vervangen (zo werk je je
  "product" bij). Klik op een programma van de kaart: **Install on this server** zet het op jouw server (een diagram staat
  dan nog uit: zet het zelf aan; bestaat de naam al, dan krijgt het een nummer, "Mine car 2"), **Delete from card** gooit
  het van de kaart. De code van een open programma kun je daar eerst lezen. Op een computer moet Logic op **Use** staan om
  te kopiëren of te installeren.
- **Op slot** (jouw keuze: "je kunt de code niet zien anders zou je die kunnen overnemen"): wie een programma op slot
  installeert, kan het **gebruiken** (een diagram aan- en uitzetten, een robot-, drone- of RC program op een robot of RC
  Car laden en daar starten en stoppen), en weggooien. Maar niemand ziet of verandert de code: in Logic zie je alleen een
  slotje en van wie het is, Save werkt niet, en het kan niet weer op een kaart (dus niet doorverkopen door te kopiëren; de
  kaart zelf doorgeven kan wel). De code staat alleen op de server, nooit in iemands spel (ook niet in het item van een
  robot of RC Car). Een **global script** gaat altijd open op een kaart: je andere programma's hebben zijn namen nodig.
- **In Files.** De kaart is de map **sd**, helemaal bovenaan. Daarin werk je zoals in elke map (mappen, notities,
  hernoemen, weggooien). **Sleep** een bestand of map van je systeem op **sd** om het te kopiëren (zoals tussen twee
  schijven), of van de kaart op **..** om het terug te zetten; rechtsklik geeft ook **Copy to SD card** en **Copy to your
  folder** (je eigen map in /home). Zo geef je ook een handleiding mee bij een programma. **security.conf** gaat nooit mee
  (dat is de sleutel van je systeem), en of iets een valstrik is ook niet. Iemand die niet de eigenaar is en een valstrik
  kopieert, laat hem afgaan (net als openen).
- **Waar staat het?** Wat er op een kaart staat, bewaart de server (bij de wereld, `imttech_sd_cards`); op het item staat
  alleen zijn nummer en hoeveel erop staat (de tooltip). Gooi je alles van een kaart weg, dan is het weer een lege kaart.
- **Voor wie de server beheert** (`[sdCards]` in `imttech.toml`): `programs` (4, 16, 64) en `files` (8, 32, 128), voor
  de kaart van 8, 32 en 128 GB.

### Malware: iemands kern bespioneren of saboteren (sinds 16 november)
Malware is een eigen soort programma dat je schrijft om op de **Security Core van een ander** te draaien: het stuurt je
zijn IP, steelt een wachtwoord of een notitie, opent een achterdeur, of zet even zijn torentjes uit. **Alleen in het
spel**: de woorden werken alleen op Security Cores van deze mod en lijken op niets van echte hacks.

- **Schrijven.** In Logic: **+**, dan **Malware** (een rode M in de lijst). Malware begint met `when installed:` (hij is
  op iemands kern gezet en begint), `when password_typed:` (iemand typte het wachtwoord van die kern) of
  `when every(60):`. Wat hij kan:
  - `send(...)`: stuurt jou een bericht (op je **I.M.T-bril**, en in **Messages** op de kern waar je hem op een kaart
    zette);
  - `steal_file("/home/sam/notes.txt")`: stuurt jou de tekst van een bestand (hooguit 500 tekens; security.conf nooit);
  - `backdoor()`: een achterdeur, alleen voor jou (zie hieronder);
  - `disable("turrets", 30)`: zet een deel van de beveiliging een tijdje uit (`turrets`, `lasers`, `cameras` of
    `drones`, hooguit 300 seconden), daarna staat het weer zoals het was;
  - `wipe("/home/sam/notes.txt")`: gooit een bestand of map weg;
  - `spread()`: een worm (zie hieronder);
  - `on`, `off`, `toggle`, `pulse` en `wait` zoals altijd (de apparaten van die kern).
  Wat hij weet: `victim.ip`, `victim.host`, `victim.owner`, `victim.owner_online`, `victim.x/y/z`, `victim.devices`
  (de namen van de apparaten), `victim.trusted` (wie de kern vertrouwt), en na `when password_typed:` het wachtwoord in
  `typed_password`. Malware kent geen `say`, `log` of `alarm` (die zou zijn slachtoffer meteen zien), en geen global
  scripts (die heeft de kern van een ander niet; hun namen leest hij ook niet). Op jouw eigen kern draait hij nooit.
  Voorbeelden staan in de app **IMT BrowsingPower**, onder "Malware (game only)". Zet je slachtoffer het programma uit,
  dan stopt alles, ook wat nog moest gebeuren en de achterdeur.
- **Op iemands kern krijgen.** Vier manieren:
  1. **Los op een SD-kaart**: Copy locked (of Copy) zet hem erop als een gewoon diagram op slot, met dezelfde naam, waar
     niets in lijkt te staan.
  2. **Verstopt in een nuttig programma**: op de pagina van de kaart kies je met **Hide:** (rechtsboven) je malware, en
     dan **Copy locked** bij bijvoorbeeld je mijnscript. Wie dat programma installeert, krijgt de malware erbij. Dat kan
     alleen op slot: in een open programma zou hij de code zien.
  3. **Rechtstreeks, als je binnen bent**: log van ver in met je Hacking Laptop (met het wachtwoord, of door je
     achterdeur). In Logic is **SD** dan de kaart die je zelf bij je hebt (in je hand, of de eerste in je inventaris; er
     staat "in your laptop" bij). Installeer je malware ervan, en zet hem aan.
  4. **Een worm**: na `spread()` krijgt elke SD-kaart die in die kern komt de malware verstopt in zijn programma's (een
     lege kaart krijgt hem vermomd). Wie zo'n programma op een andere kern installeert, is ook besmet.
- **Traag** (jouw wens: "het is niet omdat het op je securitycore opstaat dat alles meteen gaat"): malware begint pas
  **een minuut** nadat het programma waarin hij zit aan staat. Een geïnstalleerd diagram staat uit, dus pas als je
  slachtoffer het aanzet (een robot- of RC program staat meteen "aan"). Elke actie duurt even, en zolang wacht zijn
  programma: `send` 5 seconden, `steal_file` 10, `backdoor` een minuut, `disable` 15, `wipe` 10, `spread` 20, `on`/`off`
  5.
- **Sporen** (jouw wens: "hoe meer je doet hoe harder het opvalt bijvoorbeeld door logs"): alles wat malware doet, schrijft
  een regel in **Logs** van die kern, met de naam van het programma waarin hij zit en een procesnummer, zoals
  `net: Lights (#4711) sent 52 B to 10.4.7.2` (geel: een verbinding naar buiten) of
  `device: Lights (#4711) switched the turrets off for 30 s`. Verder: **Monitor** toont zijn proces ("Lights (#4711)"),
  de **SSD's** zijn voller dan je programma's samen, en op een kaart is een programma met malware erin groter dan het
  lijkt. Een **valstrik** vangt malware ook: opent hij er een, dan hoor je het meteen (en krijgt de maker niets).
- **Vinden en weggooien.** Laat een diagram je logboek nakijken met `when logged:` (bij elke nieuwe regel, met
  `log.text` en `log.kind`: `net`, `login`, `login_fail`, `device`, `system`, `trap` ...) en markeer verdachte regels
  met `flag("...")`:
  ```
  when logged:
      if log.kind == "net":
          flag("Unknown connection")
  ```
  Een gemarkeerde regel is rood in Logs, met de reden ervoor, en de knop **Flagged** toont alleen die regels; I.M.T
  waarschuwt je ook (hooguit om de 10 seconden). Gevonden? Gooi het programma weg waarin hij zit (de naam staat in de
  regel): de malware gaat mee. Zet je het uit, dan doet hij niets meer. Regels van je diagrammen zelf (`log`, `alarm`)
  starten `when logged:` niet. Een backup neemt malware mee, net als je programma's.
- **De achterdeur.** Na `backdoor()` kom jij (alleen jij, de maker) met je **Hacking Laptop** binnen met elk
  wachtwoord, ook als de kern er geen heeft, zonder de regel "logged in remotely" en zonder alarm. Wel een spoor:
  `net: Lights (#4711) let a connection in on port 44711`. Met een telefoon of een bril werkt hij niet.
- **De keylogger.** Typt iemand het goede wachtwoord van die kern (van ver met een laptop, een telefoon of een bril, of
  een nieuw wachtwoord in Settings), dan krijgt elke malware met `when password_typed:` het in `typed_password`.
  **Gebruik daarom nooit een echt wachtwoord** (een dat je buiten Minecraft gebruikt): Settings zegt het ook.
- **Voor wie de server beheert** (`[malware]` in `imttech.toml`): `startDelaySeconds` (60), `sendSeconds` (5),
  `stealFileSeconds` (10), `backdoorSeconds` (60), `disableSeconds` (15), `wipeSeconds` (10), `spreadSeconds` (20),
  `switchSeconds` (5) en `maxStolenChars` (500).

### Licht: de Arc Lamp en de lichtschakelaar
De **Arc Lamp** (ijzer, glazen ruiten, gloeisteen en een computerchip) is een lamp met **lichtniveau
100**. Een gewone lamp in Minecraft houdt op bij 15: dat licht reikt zo'n 15 blokken. Deze lamp geeft
tot **85 blokken** ver vol licht, en daarna dooft het licht zacht uit tot 100 blokken. Monsters
spawnen er niet.
- **Elke kamer zijn eigen lamp.** Het licht gaat in **rechte lijnen**, zoals echt licht: alles wat de
  lamp kan "zien" wordt licht. Het gaat niet door muren en niet om hoeken, en een **dichte deur of
  luik** houdt het ook tegen. Door glas en water gaat het wel. Staat er een deur open, dan valt er een
  bundel licht door de opening, maar de kamer ernaast wordt niet helemaal licht. Onder een dichte deur
  door komt wel een beetje gewoon licht, zoals bij een fakkel. Een lamp in het plafond verlicht de hele
  kamer eronder; een lamp die ín een muur zit, schijnt naar beide kanten.
- Hij werkt **alleen op netstroom**: stroom = aan, geen stroom = uit. Een aan/uit-knop heeft hij
  niet. Hang hem met een stroomkabel aan een generator, of zet hem er direct tegenaan. Op niveau 100
  gebruikt hij 2 stroom per tick zolang hij brandt (een volle warmtegenerator houdt hem ruim acht
  minuten aan).
- Kan het net hem niet bijhouden (te weinig generatoren, 's nachts op zonnepanelen), dan gaat hij uit, en
  probeert hij het pas na **30 seconden** opnieuw (`[power] arcLampRetryTicks`, 600 ticks; 0 = meteen),
  tenzij er aan het net iets verandert: een schakelaar, een kabel, een generator erbij. Vul je alleen een
  generator bij, dan wacht hij die 30 seconden wel. Zo knippert hij niet meer elke paar seconden aan en
  uit (elke keer rekende de server zijn licht tot 85 blokken ver opnieuw uit: lag op een server).
- De eerste keer duurt het een halve seconde voor het veld licht is: de lamp meet hoe ver zijn licht
  komt. Daarna gaat hij met de schakelaar meteen aan en uit. Bouw je in zijn licht (of doe je een deur
  open of dicht), dan meet hij na een ogenblik opnieuw: in een dichte ruimte wordt het dan donker.
- **Rechtsklik** op de lamp opent zijn **instelscherm** (je moet er dichtbij staan; staat hij op een
  paal, klim dan even omhoog). Rechtsboven zie je of hij brandt (ON) of geen stroom heeft (NO POWER).
  - **Brightness**: het lichtniveau, van 1 tot 100. Onder het schuifje staat wat dat betekent, zoals
    "Full light up to 25 blocks, dark after 40" bij niveau 40, en hoeveel stroom hij dan gebruikt
    (zachter = zuiniger: op 50 de helft). Tot 15 is het een gewone lamp. Schuif of klik op **-** en
    **+** voor één stapje; de lamp past zich aan zodra je even stopt met schuiven.
  Wat je kiest, onthoudt de lamp. Een nieuwe lamp staat op 100.

De **lichtschakelaar** (een hendel, een ijzeren klompje en een stroomkabel = 2 schakelaars) zet je
**óp een kabel**: aan de muur, op de vloer of aan het plafond, op een plek waar de kabel loopt (of
tussen twee kabeleinden in). **Rechtsklik** zet hem om:
- **aan** (blauw lampje): de stroom gaat erdoorheen alsof er gewoon kabel ligt;
- **uit** (rood lampje): daar houdt de stroom op. Alles wat erachter hangt, je lampen maar ook al het
  andere, krijgt geen stroom meer uit wat ervoor hangt.

Let op: de schakelaar moet *in* de kabel zitten. Staat hij naast de kabel, dan loopt de stroom er
gewoon langs. Wie hem neerzet, vindt hem ook in de redstone-lijst van I.M.T (G > Tech, als
"Light switch 1"), zodat je je lichten op afstand aan en uit zet. De getallen staan in
`config/imttech.toml` onder `[lights]` (`arcLampMaxLevel` is het hoogste lichtniveau dat je
kunt kiezen, tussen 15 en 128); wat een lamp aan stroom gebruikt staat onder `[power]`.

### De server: je redstone programmeren
Met een **server** programmeer je de redstone van je basis: "houdt iemand een kaart van de groep lab
tegen de lezer, open dan de kluis 3 seconden; anders alarm". De server hangt aan je
**beveiligingskern** (Security OS).
1. **Bouwen**: zet **Server Racks** binnen 200 blokken van je kern, naast of op elkaar: samen zijn
   ze één server, je **datacenter** (een los rack draait niet mee). Geef ze stroom met een kabel;
   racks geven de stroom aan elkaar door. Een rack heeft **geen scherm**: op de voorkant zitten acht
   vakjes in twee kolommen, en je **klikt de onderdelen er rechtstreeks in**, zoals boeken in een
   boekenkast (rechtsklik met het onderdeel op een leeg vakje; rechtsklik op een vol vakje haalt het
   eruit, in je rugzak). Bovenaan twee vakjes voor een **CPU** of **GPU**, daaronder twee voor **RAM**
   of een **SSD**, en onderaan vier voor **fans**; een onderdeel dat niet in een vakje past, blijft in
   je hand ("this bay takes a CPU or GPU"). Je ziet op de voorkant wat erin zit; draait het rack mee,
   dan knipperen de lampjes en draaien de fans. Elk rack met iets erin heeft minstens één **fan**
   nodig, anders wordt het te heet (zie hieronder, "Het datacenter").
   **Hoe snel** (12 november): dat hangt af van hoeveel **apparaten** je diagrammen gebruiken. Met
   **1 CPU** kunnen je diagrammen **10 apparaten** tegelijk gebruiken (of met 2 GPU's: een GPU telt voor
   je redstone half), en dan reageren ze meteen. Elk apparaat te veel maakt ze **10% trager**: met 11
   apparaten op 1 CPU wacht een diagram 0,6 s, met 15 apparaten 3 s, en vanaf 20 apparaten 6 s (zo traag
   als het kan). Met 2 CPU's gaan 20 apparaten meteen, met 3 CPU's 30. Een apparaat telt als een blokje
   het bij naam noemt: elke keycardlezer, elk codepaneel, elke knop of hendel in `when keycard("...")` en
   zo, en elk relais, elke laserpoort, koepel, torentje of schakelaar in `on(...)`, `off(...)`,
   `toggle(...)`, `pulse(...)` of `when turned_on(...)` (een groep telt voor alles wat erin zit). Twee
   lezers met dezelfde naam zijn twee apparaten; een apparaat dat je vaker noemt telt één keer, en een
   apparaat dat geen enkel diagram (dat aan staat) noemt, telt niet. In de app **Monitor** zie je
   rechts "devices 12 / 10" en hoeveel trager het is.
   **RAM** voedt de CPU's en GPU's: een latje RAM is **8 GB**, en elke 10 CPU's of GPU's hebben
   **64 GB RAM** nodig (8 latjes). Heb je minder, dan draait alles naar verhouding trager (de helft van
   het RAM = alsof je de helft van je CPU's hebt). Een **SSD** (**200 GB**) is alleen **opslag**: daar
   staan je diagrammen (2 MB per blokje) en backups op, en meer SSD's maken niets sneller. Zonder
   rekenkracht, RAM of een SSD draait de server niet. De tooltips van de onderdelen tonen altijd de
   getallen uit je config.
   **Een naam**: sluip + rechtsklik met een lege hand op een rack en geef het een naam (bijvoorbeeld
   "rack1"; mag als jij het neerzette of als je in de basis vertrouwd bent). Onder die naam staat het in
   de app **Monitor**, met zijn eigen cijfers (zie hieronder).
2. **Apparaten**: zet relais (of laserzenders, torentjes, koepels) neer en geef ze met je bril een
   naam ("Vault door"): met die naam noem je ze in je diagram. Een **groep** werkt ook: `on("base")`
   zet alles in `base` aan, ook wat in groepen eronder zit. Een **Keycard Reader** en een
   **Code Panel** aan de muur krijgen ook een naam ("Reader 1", of uit een aambeeld). Een andere
   naam geef je op de desktop in de app **Devices**: klik **Rename** bij de lezer of het paneel,
   typ de naam en druk Enter (Esc = laat maar). Daar zie je ook in hoeveel diagrammen hij staat:
   staat er "in no diagram" na een nieuwe naam, dan gebruikt je diagram nog de oude naam.
   Een **keycardlezer** of **codepaneel** hernoem je ook ter plekke: **sluipen + rechtsklik met een
   lege hand**. Dat mag alleen wie hem neerzette, of wie vertrouwd is in de basis waar hij hangt (de
   eigenaar van de kern en zijn vertrouwde spelers). Bij een lezer hoort een ander dan
   "This keycard reader belongs to ..."; bij een paneel telt zijn klik gewoon als een toets (iedereen moet
   een code kunnen tikken). Onder het naamvak zie je meteen hoe je hem in een diagram noemt
   (`when keycard("Lab door"):` of `when codepanel("Front door"):`), en typ je een andere naam, dan
   zegt het scherm in het oranje dat je die ook in je diagrammen moet veranderen. Enter of **Save**
   bewaart, Esc laat het zoals het was. Een lezer of paneel van vóór 13 oktober wordt van wie er als
   eerste op sneak-klikt (in iemands basis kan dat niet).
3. **Keycards**: craft lege kaarten en schrijf ze op de desktop in de app **Keycards** (een naam en
   een van acht kleuren; ze krijgen een eigen nummer). Sinds 25 oktober zitten kaarten in **groepen**
   in plaats van niveaus. Links in de app staan je groepen als een boom (een groep kan in een andere
   groep zitten, zoals `night shift` in `security` in `staff`), rechts de kaarten van de groep die je
   kiest. Een nieuwe kaart komt in de gekozen groep. **Sleep** een kaart op een groep om hem ook daarin
   te zetten (een kaart mag in meer dan één groep zitten), en met **Remove** haal je hem er weer uit.
   **Klik op een kaart** voor zijn info (sinds 27 november): al de groepen waar hij zelf in zit, elk met een knop
   **Remove** (één klik en hij is eruit; terugslepen maakt het ongedaan), en in het grijs de groepen waar hij ook voor
   telt via een groep erboven (`staff`, `via security`). **Back**, Esc of een regel links brengt je terug naar de lijst.
   Sleep een groep op een groep om hem erin te steken, of op **All cards** om hem bovenaan te zetten.
   Onder de groepen staan **New**, **Rename** en **Delete**; gooi je een groep weg, dan schuift wat erin
   zat een laag omhoog. Hooguit 32 groepen per netwerk. De groepen staan in de kern, niet op de kaart:
   zet je een kaart in een andere groep, dan geldt dat meteen, ook als iemand anders hem al heeft.
   Een verloren of gestolen kaart **blokkeer** je daar. Geblokkeerde kaarten staan onderaan de lijst;
   met **Delete** (of **Delete blocked** bij All cards voor allemaal tegelijk, twee keer klikken) gooi
   je ze echt weg, zodat de lijst niet vol en rommelig wordt. Het nummer van een weggegooide kaart komt
   nooit meer terug. Kaarten van vóór 25 oktober (met een niveau) houden hun kleur en komen in de groepen
   `level 1` tot `level 5`. Die zitten in elkaar, dus `card.in_group("level 3")` doet wat
   `card.level >= 3` vroeger deed.
   **De code tik je op het paneel zelf** (sinds 1 december, jouw wens: "je moet ipv een code GUI openen de code ingeven
   door visueel er op de klikken"). Er gaat geen scherm meer open: op het **Code Panel** staan twaalf toetsen (1 tot 9,
   de rode **C**, de 0 en de groene toets met het vinkje, **OK**), en je klikt ze met rechts aan in de wereld. De toets
   waar je naar kijkt, licht zacht op. Elk cijfer is een groen blokje op het schermpje van het paneel (nooit het cijfer
   zelf), hooguit acht; **C** wist alles; **OK** stuurt de code naar de kern, en dan beslist je diagram zoals altijd
   (het lampje wordt oranje, dan groen of rood). Eén klik is één toets: houd je de knop in, dan herhaalt hij niet. Tik
   je 10 seconden niets, dan vergeet het paneel wat er stond (`codePanelTimeout` onder `[security]`). De toets die je
   indrukt, flitst even, ook voor wie naast je staat: **meekijken kan dus**, zoals bij een echt paneel (aan het geluid
   hoor je niet welk cijfer het was). Het paneel heeft één rij cijfers, van wie er ook op drukt. Zonder stroom of na een
   EMP doen de toetsen niets. Met de Bypass Kit in je hand is je klik voor de kit.
   **Een lezer weet niet wie de kaart vasthoudt** (15 november), **en een codepaneel niet wie de code
   intikt** (20 november, jouw wens: "als je een code ingeeft mag je niet kunnen cheken wie die ingeeft").
   In het logboek staat "Someone used card #1001 (staff) at Lab door" en "Someone
   entered a code at Front door", nooit een naam, en na `when keycard(...)` en `when codepanel(...)` bestaat
   `player.name` niet. `player.trusted` en `player.owner` bestaan **nergens** meer: een diagram kan niet
   nagaan of het de eigenaar, een vriend of een dief was (Logic zegt het als je ze toch typt). Een diagram
   dat je eerder bewaarde en dat dat nog doet, draait wel, maar krijgt nu een lege naam en `false`: keek je
   deur naar `player.trusted`, dan blijft hij dicht, en het logboek zegt waarom. Wie jouw kaart steelt
   (zakkenrollen, een lichaam doorzoeken) of je code afkijkt of kraakt, komt dus echt binnen, tot je die
   kaart blokkeert of de code verandert. Wil je weten wie er aan de deur staat, hang dan een camera bij de
   deur, of gebruik een netwerkknop of een Auth Console: daar kent je diagram de naam nog (`player.name`,
   voor "Senne is at the door"). Zegt je diagram na een kaart of een code `alarm(...)`, dan staat er geen
   naam achter het alarm, maar je beveiliging jaagt wel op wie er stond (nooit op jou of je vertrouwde
   spelers).
4. **Programmeren**: de app **Logic** op de desktop. Links je diagrammen, rechts de code; de knop
   **Blocks** toont hetzelfde als blokjes met draadjes (en **Code** weer terug). **Check** zoekt
   fouten, **Save** zet het op de server, de app **IMT BrowsingPower** op de core heeft de tutorials (er is
   geen Help-paneel meer in Logic: zie hoofdstuk 152). **Ctrl+Spatie** in de code toont wat je op die plek kunt typen: aan de
   linkerkant de whens en `def`, in een blok de acties en je eigen defs, na `if` de gegevens die bij
   de trigger passen, en tussen aanhalingstekens de namen van je apparaten, lezers en panelen.
   Pijltjes kiezen, Enter of Tab vult in, Esc sluit; verder typen maakt de lijst korter. Na `card.`
   of `on("` gaat het lijstje vanzelf open. Een voorbeeldgetal uit het lijstje (de 2 van `wait(2)`)
   vult Tab niet in: je krijgt `wait()` met de cursor tussen de haakjes, klaar voor jouw getal.
   **Een nieuw programma is leeg** (sinds versie 2.21): na **+** staat er geen voorbeeldcode meer in die je eerst moet
   weghalen, alleen een grijze uitleg die niet in je code komt (weg zodra je typt). Een nieuw global script heeft alleen
   de regel `global`, want die maakt er een global script van. Code die je vaak gebruikt, bewaar je als **template**:
   druk links onder je diagrammen op **Templates**, typ een naam en druk op **Save as template**. In een nieuw, leeg
   programma staan je templates dan in die grijze uitleg: klik er een aan en de code staat erin (in het paneel Templates
   kan het ook). Staat er al code, dan vraagt de eerste klik of je die wil vervangen, en Ctrl+Z geeft hem terug. Een
   template hoort bij één soort programma: robottemplates zie je bij robotprogramma's, servertemplates bij
   serverdiagrammen (die van een global script met een oranje **G**), en zo ook bij drone- en RC programs. Dezelfde naam
   nog eens bewaren vervangt hem, en met de **x** gooi je er een weg (twee keer klikken). Je templates staan op **je eigen
   pc**, in `imttech/script_templates.json` in je Minecraft-map: je hebt ze in elke wereld en op elke server, en niemand
   anders ziet ze. Hooguit 100 templates, elk hooguit 8000 tekens.

De code lijkt op Python: wat ingesprongen staat (4 spaties), hoort bij de regel erboven.
```
when keycard("Lab door"):
    if card.in_group("lab"):
        accept()
        pulse("Vault door", 3)
    else:
        deny()
        alarm("Wrong card at the lab")
```
- **Begin met** `when keycard("...")`, `when codepanel("...")`, `when button("...")`, `when lever("...")`
  (een netwerkknop of -hendel, zie **Het netwerk**), `when turned_on("...")`, `when turned_off("...")` of
  `when every(10)` (elke 10 seconden).
- **Kies** met `if ...:`, `elif ...:` en `else:`, met `and`, `or`, `not` en `==`, `!=`, `<`, `>`,
  `<=`, `>=`. Je kunt kijken naar `card.in_group("...")`, `card.valid`, `card.number`, `card.name`,
  `code` (tekst: `code == "4321"`), `lever.on` (na `when lever`),
  `player.name` (wie het deed, na een knop, hendel of verzoek; **niet na een keycard of een codepaneel**: die weten niet wie het was; `player.trusted` en `player.owner` bestaan niet meer), `is_night`, `is_day` en `is_on("...")` (ook een netwerkhendel). `card.in_group("staff")` is waar als de kaart in de groep `staff` zit, of
  in een groep die (ergens) in `staff` zit; alleen voor een geldige kaart (van jouw netwerk en niet
  geblokkeerd), dus `if card.in_group("staff"):` is op zichzelf al veilig. Hoofdletters maken niet uit,
  en `'staff'` mag ook.
- **Doe** `on(...)`, `off(...)`, `toggle(...)`, `pulse("...", 3)`, `wait(2)`, `accept()` en `deny()`
  (groen of rood lampje op de lezer of het paneel), `say("...")` (I.M.T zegt het je),
  `log("...")` en `alarm("...")` (alarm, en de beveiliging jaagt op wie het deed; na een kaart staat er geen
  naam achter).
- **Eigen blokken** (functies): schrijf stappen één keer met `def naam():` (aan de linkerkant, de
  stappen eronder) en gebruik ze in zoveel whens als je wil met `naam()`. Zo laten een kaart en een
  code dezelfde deur opengaan:
  ```
  def open_lab():
      accept()
      pulse("Lab door lock", 3)

  when keycard("Lab door"):
      if card.in_group("lab"):
          open_lab()

  when codepanel("Lab panel"):
      if code == "4321":
          open_lab()
  ```
  Een def mag andere defs gebruiken, maar niet zichzelf. Gebruikt hij `card.in_group(...)` of `accept()`,
  dan werkt hij alleen in een when die daarbij past (Check zegt het je). In de blokjes is een def
  een paars **DEF**-blok met de stappen erachter, en **use def** voert hem uit.
- **Rekenen**: `+ - * /` met haakjes (keer en delen gaan voor), een minteken (`-20`), en met `+` plak
  je tekst aan elkaar: `if count * 2 - 1 >= 5:`, `say("Card " + card.number)`. Een bericht
  (`say`, `log`, `alarm`) en de seconden (`wait`, `pulse`) mogen een berekening zijn: `wait(delay * 2)`.
  Een apparaat is meestal gewone tekst tussen aanhalingstekens, maar mag sinds 4 november ook een naam of
  berekening zijn (zie "Parameters" hieronder). Delen door 0 geeft 0.
- **Tekst met namen erin** (sinds 19 oktober): zet een `$` voor de tekst, en wat tussen `{` en `}` staat,
  wordt ingevuld: `say($"This is test {count}")` zegt "This is test 3". Sinds 16 november mag er ook een `f`
  voor staan, zoals in Python: `f"This is test {count}"` is hetzelfde. Tussen de haakjes mag een naam, een
  gegeven of een berekening staan: `$"Round {i + 1} of {count}"`, `$"Card {card.name} (#{card.number})"`.
  Een getal komt er zonder overbodige nullen in, en `true`/`false` als woord. Wil je een gewoon haakje in de
  tekst, schrijf dan `{{` of `}}`. Het werkt overal waar tekst mag (een bericht, `naam = ...`, een `if`), en
  ook als naam van een apparaat. Zo zet je een rijtje apparaten met dezelfde naam en een ander getal aan:

  ```
  for i in range(3):
      on(f"gate {i}")
  ```

  zet "gate 0", "gate 1" en "gate 2" aan (`range(3)` telt vanaf 0; wil je 1 tot 3, schrijf dan `range(1, 4)`).
  Met `+` gaat het ook: `on("gate " + i)`. Let op de spatie: `"gate" + i` geeft "gate0". Ook `is_on` kan het:
  `if is_on(f"gate {i}"):`. Het werkt overal, niet alleen in een lus: `n = 2` en dan `on(f"gate {n}")`,
  `say(f"Gate {n} is open")`, `pulse(f"gate {n}", 3)`, `log(f"Round {n} of {count}")`, of een def met
  `pulse(f"Door {nr}", 2)`. Sinds hoofdstuk 135 ook in een **`when`-regel**, met de namen van bovenaan je
  programma:

  ```
  room = "Lab"

  when keycard(f"{room} door"):
      accept()
      pulse(f"{room} lock", 3)
  ```

  Verander je bovenaan `room = "Vault"`, dan werkt alles voor de kluis. Een when moet al weten op welk
  apparaat hij wacht voor er iets draait, dus hij neemt de **beginwaarde** van die namen (zoals ze bovenaan
  staan, en een `int` afgerond zoals altijd: `int n = 7 / 2` geeft "Gate 3"): krijgt `room` tijdens het
  draaien een andere waarde, dan blijft hij op "Lab door" wachten. Een naam die pas in de when bestaat (`i`
  van een lus, `card.name`, `code`) kan in de when-regel zelf niet, en ook een gedeelde naam van een global
  script niet (die kan later veranderen); dat zegt Check. Bovenaan mag een gedeelde naam wel:
  `door = f"{building} lab door"`. In de blokjes staat de uitgerekende naam ("Lab door"), maar de f-tekst gaat
  mee: hij komt terug als `$"{room} door"`, en verander je `room` in de blokjes, dan rekent Save de naam
  opnieuw uit. Typ je in de blokjes zelf een andere naam in het when-blokje, dan is het weer een vaste naam.
- **Namen** (variabelen): `count = 0` helemaal links is een naam voor het hele programma; hij houdt
  zijn waarde tussen de runs (tot je het programma opnieuw bewaart). `count = count + 1` in een when of
  def geeft hem een nieuwe waarde. Een naam die je pas in een when maakt, bestaat alleen in die run; een
  def heeft zijn eigen namen (hij ziet de namen van de when die hem gebruikt niet). Een getal blijft een
  getal en tekst blijft tekst.
  ```
  count = 0

  when keycard("Lab door"):
      count = count + 1
      if count >= 3:
          alarm("Three cards at the lab: " + card.name)
          count = 0
  ```
- **Lussen** (zoals in Python, sinds 16 oktober): `for i in range(3):` doet de stappen eronder 3 keer,
  en `i` telt mee: eerst 0, dan 1, dan 2. `for i in range(1, 4):` telt 1, 2, 3 (tot de 4, die telt niet
  meer mee). Het bereik mag een naam of een berekening zijn (`range(count)`, `range(1, n + 1)`), en `i`
  gebruik je zoals elke naam (`say("Round " + i)`); na de lus houdt hij zijn laatste waarde.
  `while count < 3:` herhaalt zolang de voorwaarde klopt, en `while true:` steeds opnieuw. `break`
  springt uit de binnenste lus. Een lus laat de server nooit hangen: een run doet hooguit 64 blokjes per
  tick en gaat de volgende tick verder. Maar een `while true` zonder `wait` houdt wel een stukje RAM bezet
  en laat je CPU's hard werken (je datacenter wordt warm): zet er een `wait` in.
  ```
  when turned_on("Alarm button"):
      for i in range(1, 6):
          log("Siren " + i)
          pulse("Siren lamp", 0.5)
          wait(1)
  ```
  In de blokjes is een lus een roze blokje met twee uitgangen: **do** (rechtsboven: de stappen erin) en
  **after** (onderaan: wat erna komt). Een **FOR**-blokje heeft een vak voor de naam die telt (`i`) en een
  vak voor het bereik (`3`, of `1, 4`); een **WHILE**-blokje een vak voor de voorwaarde. Een naam een
  waarde geven is een geel **SET**-blokje, een naam helemaal links een **AT START**-blokje (met een vak
  voor de naam en een vak voor de waarde).
- **Soorten** (sinds 4 november; sinds 27 november met het soort-woord **voor** de naam, zoals in C# en zoals
  bij een parameter): `int count = 0`, `float speed = 1.5`, `string mode = "day"`, `bool lockdown = false`. Zo'n naam houdt
  die soort: een `int` is een heel getal (krijgt hij 2,5, dan wordt het 2; `7 / 2` wordt 3, zoals in C++),
  een `float` een kommagetal, een `string` tekst en een `bool` waar of onwaar. Zonder soort-woord raadt de
  taal de soort uit de waarde, zoals altijd. Aan het begin van een regel toont Ctrl+Spatie de vier soorten.
  Tot 27 november schreef je het soort-woord achter de naam (`count: int = 0`): code die je al bewaard had,
  zet de mod bij het laden vanzelf om (ook op een RC Car, een SD-kaart en in je templates), en typ je het nog
  zo, dan zegt Check hoe het nu moet.
- **Korter rekenen** (sinds 27 november): `count += 1` is hetzelfde als `count = count + 1`. Zo ook `count -= 1`
  (aftrekken), `count *= 2` (keer) en `count /= 2` (delen); `name += "b"` plakt tekst erachter. Het werkt in een
  when of def, op een naam die al een waarde heeft. In de blokjes staat de lange vorm (`count + 1`) in het
  SET-blokje; je eigen korte regel blijft in je code staan zolang je in de blokjes niets verandert.
- **Parameters** (sinds 4 november): een def kan waarden meekrijgen: `def open_door(string door, float secs):`
  en dan `open_door("Vault door", 3)`. Sinds 15 november schrijf je het **soort-woord vóór de naam, zonder dubbele
  punt**, zoals in C# (`bool temp`, niet meer `temp: bool`); het soort-woord mag ook weg (`def open_door(door):`, dan
  past elke waarde). Code die nog met de oude vorm bewaard is (in een diagram, een robot, een RC Car of een Training
  End), wordt bij het laden van de wereld vanzelf omgedraaid; je commentaar blijft staan. Typ je toch nog
  `door: string`, dan zegt Check hoe het nu moet. Na `def naam(` toont Ctrl+Spatie de vier soorten.
  Binnen de def is `door` een gewone naam, ook als **apparaat**:
  `pulse(door, secs)`. Zo typ je minder: één def die accepteert, logt en de deur opent, voor elke deur.
  Check kijkt na of je er genoeg waarden bij zet, en van de goede soort. Een apparaat mag daardoor
  overal een naam of berekening zijn: `on(door)`, `on("Lamp " + i)`, en sinds 16 november ook `is_on(door)`
  (in een `when`-regel alleen met namen van bovenaan dit programma, zie "Tekst met namen erin"); met iets dat geen waarde heeft
  (`on(Lamp)`, `is_on(Lamp)`) zegt Check dat je het tussen aanhalingstekens moet zetten.
  ```
  def open_door(string door):
      accept()
      log("Opened " + door)
      pulse(door, 3)

  when keycard("Lab door"):
      if card.in_group("lab"):
          open_door("Lab door lock")
  ```
- **Global scripts** (sinds 4 november): een diagram waarvan de eerste regel `global` is, mag alleen defs en
  namen bevatten, en die kan **elk diagram** van dezelfde kern gebruiken. Een def erin
  (`def activate_alarm():`) roep je overal aan; een naam erin (`bool lockdown = false`) is een
  **gedeelde naam**: elk diagram leest en verandert dezelfde waarde (een hendel zet `lockdown = true`, een
  keycardlezer kijkt `if lockdown: deny()`), en de kern bewaart hem, ook na een herstart en na opnieuw
  bewaren (alleen een nieuwe naam of een andere soort begint opnieuw). Je mag zoveel global scripts hebben
  als je wil; dezelfde def of naam twee keer maken mag niet (ook niet in een gewoon diagram: Check zegt
  het). Maak er een met **+ > Global script** in de app Logic (hij begint met alleen de regel `global`); in de lijst
  staat er een oranje **G** bij,
  en in de blokjes is het een vinkje **global script** bovenaan het palet (alleen DEF-blokken en AT
  START-namen). Ctrl+Spatie toont de defs en gedeelde namen van je global scripts.
  Een robot- of droneprogramma mag een global def ook gebruiken (als er niets in staat dat alleen de
  server kan) en leest en schrijft de gedeelde namen via zijn verbinding met de kern.
  ```
  global

  bool lockdown = false

  def activate_alarm():
      alarm("Base lockdown!")
      on("Siren")
  ```
- **Je logboek laten nakijken** (sinds 17 november): `when logged:` begint bij elke nieuwe regel in het logboek van
  je kern, met `log.text` (de tekst van de regel) en `log.kind` (de soort: `login_fail` voor een fout wachtwoord,
  `login`, `trap` als een valstrik afging, `entry`, `device`, `system`, `owner`, `zone`, `heat` of `training`). Met `flag("...")` markeer je die regel: in **Logs** wordt hij rood, met de reden ervoor, en I.M.T
  waarschuwt je in Messages en op je bril (hooguit om de 10 seconden, ook als er veel tegelijk gemarkeerd worden). De
  reden mag berekend zijn, ook met een f-tekst: `flag(f"Wrong password ({fails} so far)")` (zie het voorbeeld). `flag(...)` werkt alleen in een
  `when logged:` (of in een def die je daar aanroept). Regels van de soort `logic` en `alarm` starten `when logged:`
  nooit: wat je diagrammen en robots zelf zeggen of loggen (`say`, `log`, `alarm`), meldingen van de server (zoals "Too
  many triggers") en alarmen. Zo kan een diagram zichzelf niet eindeloos starten. Per seconde kijkt het hooguit 10
  nieuwe regels na (los van je andere triggers: je deuren en lezers blijven gewoon werken); de rest slaat het over, en
  dat zegt het logboek. Een markering schrijft zelf geen regel, en blijft bewaard. Had een oud diagram al een naam
  `flag` of een def `flag()`, dan blijft die werken. Voor wie de server beheert: `[logic] flagAlertSeconds` (10) en
  `loggedPerSecond` (10).
  ```
  fails = 0

  when logged:
      if log.kind == "login_fail":
          fails = fails + 1
          flag(f"Wrong password ({fails} so far)")
      elif log.kind == "trap":
          flag("Trap opened")
  ```
- `repeat(3):` en `forever:` bestaan niet meer (jouw notitie van 16 oktober: "een for en while is
  voldoende"). Een diagram dat ze nog had, zet de server bij het laden om: `repeat(3):` wordt
  `for i in range(3):` (een lus in een lus krijgt `j`, dan `k`; gebruikte je zelf al een naam `i`, dan
  begint hij bij `j`), en `forever:` wordt `while true:`. Je commentaar blijft staan. Typ je ze toch, dan
  zegt de code wat je nu schrijft.
- Had een diagram van vóór 15 oktober een def die nu een woord van de taal is (`repeat`, `while`,
  `forever`, `break`, `set` of `var`, en sinds 4 november `global`, `int`, `float`, `string` of `bool`),
  dan heet die def nu `repeat_1` (ook waar hij gebruikt wordt).

Neemt iemand je kern over, dan krijgt hij ook je diagrammen en kaarten. De code van een codepaneel
staat alleen in je diagram, niet in het logboek.

### Autorisatiecodes en de Auth Console
Je kern heeft een **autorisatiecode**: een getal van (standaard) zes cijfers dat **elke vijf minuten
verandert**. Je ziet hem op de desktop in **Status** (en wanneer de volgende komt), ook via de laptop en de
GSM; iedereen die de desktop mag openen, ziet hem. In **Settings** stel je per kern in hoe lang hij is (4 tot
8 cijfers), om de hoeveel minuten (1 tot 60), en of de **vorige code** nog mag.

Op een **codepaneel** gebruik je hem in je diagram, zonder een vaste code in je code te zetten:

    when codepanel("Vault"):
        if auth.valid:
            accept()
        else:
            deny()

- `auth.valid`: de getypte code is de code van nu (of de vorige, als dat in Settings aan staat).
- `auth.old`: het was de vorige code. Die komt **altijd in het logboek** ("used the previous
  authorization code"), ook als hij nog mocht.
- `auth.code`: de code van nu, als tekst (overal in een serverdiagram te gebruiken).

De **Auth Console** (tab Security, naast het codepaneel) is een kastje met één knop: wie erop drukt,
**vraagt toegang**. Het lampje wordt oranje, jij krijgt een bericht, en op de desktop (ook via de laptop en
de GSM) staat het verzoek in de app **Requests** met **Accept** en **Deny**. Zonder antwoord binnen 30
seconden is het geweigerd. Het antwoord start je diagram:

    when request("Gate"):
        if request.accepted:
            pulse("Gate door", 5)
        else:
            say(player.name + " may not come in")

Een naam geven: sneak + rechtsklik met een lege hand, of in Devices (AUTH CONSOLES). Zonder stroom of
netwerk doet de knop niets, net als bij een codepaneel; een EMP legt hem even plat. Alles komt in het
logboek: wie vroeg, wie antwoordde (of dat niemand deed).

De standaardwaarden staan in `config/imttech.toml` onder `[security]` (`authCodeLength`, `authCodeMinutes`,
`authOldCodes`, `authRequestSeconds`) en `[power]` (`authConsoleUpkeep`).

### Het datacenter: warmte, backups en het brein
Je racks samen zijn je **datacenter**. Het wordt warm, je kunt aflezen hoe hard het werkt, je maakt
er backups van, en het brein van I.M.T draait erop. Sinds 13 november draait ook **je bril** erop: alles wat hij
uitrekent (de satelliet, de scans, opdrachten aan je drones, navigeren) neemt rekenkracht en RAM, en je waypoints
staan op je SSD's. Zonder datacenter kan de bril dat niet meer. Zie "De bril draait op je datacenter, en is minder
sterk" bovenaan dit hoofdstuk.

- **Warmte, per rack**: je CPU's, GPU's, RAM en SSD's werken samen als één server, maar **elk rack
  heeft zijn eigen temperatuur**. Elk onderdeel maakt warmte in zijn eigen rack (een CPU 2 W, een
  GPU 3 W, meer als ze hard werken; RAM en SSD's een halve watt). Een **Server Fan** (recept: ijzer,
  ijzeren tralies, redstone = 2 fans) koelt 6 W weg, maar **alleen in zijn eigen rack**: een fan in
  het rack ernaast helpt niet. **Zonder fan raakt de warmte er niet uit**: dan wordt het rack steeds
  warmer, ook als er alleen RAM of een SSD in zit (dan wel langzaam). Dus: elk rack met iets erin
  heeft minstens één fan nodig, en er passen er vier in. Met fans gaat de temperatuur in ongeveer een
  minuut naar 25° plus 8° voor elke watt die de fans niet wegkoelen. In de app **Monitor** zie je per
  rack zijn temperatuur (nu en waar hij heen gaat, of "rising" zonder fan), zijn warmte en koeling, en
  hoeveel fans er nog in moeten ("Add 2 fans").
- **Te warm** gaat stap voor stap, per rack. Is één rack warmer dan **70°**, dan werkt de hele
  server op halve snelheid (alles werkt samen, dus het warme rack remt de rest af) en waarschuwt
  I.M.T je, met de naam van dat rack (of waar het staat). Vanaf **90°** slijten de onderdelen in dat
  rack (een balkje onder het icoon) en gaan ze één voor één kapot. Blijft een rack **10 seconden
  boven 110°**, dan vat het vlam: je hebt 10 seconden om je onderdelen eruit te klikken, dan is het
  weg met alles erin.
- **Een SSD kapot of verbrand = alle diagrammen en keycards weg** (ze staan verspreid over al je
  SSD's). Een SSD er gewoon uithalen of een rack afbreken mag wel. Je bestanden, notities en je
  wachtwoord staan in de kern zelf en blijven.
- **Aflezen**: alleen in de app **Monitor** op de desktop, zoals Taakbeheer. Bovenaan per tegel
  rechtsboven hoeveel procent er **nu in gebruik** is, en eronder hoeveel dat is **van het totaal**:
  CPU (bijvoorbeeld 3%, van "4 CPU, 2 GPU"), BRAIN (van je breinkracht), **RAM** ("1 GB / 48 GB": de
  diagrammen die bezig zijn, en wat de CPU's en GPU's innemen terwijl ze werken; denkt I.M.T na, dan
  loopt het op), **SSD** ("4 MB / 2 TB": wat er op staat) en TEMP (het heetste rack). Links al je racks met hun **naam** (zonder naam hun nummer en plek), hun onderdelen
  (rood streepje = versleten), hun temperatuur en hoeveel fans er nog in moeten ("+1 fan"). **Klik op
  een rack** en rechts staan zijn eigen cijfers: zijn acht vakjes in het klein, temperatuur, warmte en
  koeling, slijtage, en wat je moet doen. Klik er nog eens op voor de hele server: hoeveel CPU's en
  GPU's, of er genoeg RAM is ("RAM 48 GB, need 25.6 GB", oranje als het te weinig is), hoe snel de
  diagrammen en I.M.T zijn, de koeling ("Fans: rack2 +1") en welke diagrammen er nu bezig zijn ("5 starting (5.7 s)" zijn
  diagrammen die nog op de reactietijd van je server wachten; "waiting for RAM" alleen als het RAM echt
  vol is).
- **Backups**: bouw een tweede datacenter (een andere kern met racks, ver genoeg weg). In de app
  **Backup** kies je met **<** en **>** waar de backups heen gaan, dan **Backup now**, of
  **Automatic** elke 5, 15 of 60 minuten. Een backup neemt plek op de SSD's van dat andere
  datacenter (daar blijven de laatste 3). Na een brand zet **Restore** je diagrammen en keycards
  terug (twee keer klikken). Brandt het andere datacenter af, dan zijn de backups daar ook weg.
- **Het brein van I.M.T** draait op het datacenter waar je bril aan hangt, waar het ook staat (sinds 15 november: de
  kern waarmee je je bril verbond, zie "Je bril verbinden met een security core"). **Zonder
  datacenter werkt er geen enkel brein**, ook het woordenboek niet: dan is het gewoon een mooie
  bril (in creative hoeft het niet). Met een datacenter duurt een antwoord de tijd van het model
  plus een vertraging zolang je datacenter nog niet sterk is: met bijna niets 12 seconden, elke CPU
  haalt er 0,05 s af (een GPU telt voor het brein dubbel), met 100 CPU's nog 7 seconden, met 200 CPU's
  2 seconden, en vanaf **240 CPU's** (of 120 GPU's) niets meer (warm: alsof je de helft hebt). Sinds
  12 november is dat het dubbele van vroeger (120 CPU's of 60 GPU's). Rechtsboven in **G > Systems >
  AI Brain** zie je op welk datacenter het draait en hoeveel het erbij zet. Terwijl ze nadenkt, werkt je
  datacenter hard (en wordt het warmer).
- **Groot genoeg** (8 november, 12 november): voor je diagrammen volstaat een klein datacenter (1 CPU per
  10 apparaten), maar I.M.T heeft een groot nodig. Een rack heeft plaats voor twee CPU's of GPU's, dus
  voor 240 CPU's (I.M.T meteen) heb je 120 racks nodig; met GPU's de helft (120 GPU's in 60 racks). Vergeet het RAM niet (per 10 CPU's of GPU's 8 latjes); een
  SSD is alleen opslag. Racks hoeven niet tegen elkaar: alle racks die met een netwerkkabel (of PoE) aan
  je kern hangen, zijn samen één server.

Alle getallen staan in `config/imttech.toml` onder `[logic]` (de stroom van een kast onder `[power]`):
`logicDevicesPerCpu` (10), `logicSlowerPerDevice` (0.1 = 10%) en `logicMaxDelayTicks` (120 = 6 s, de langste wachttijd)
voor je diagrammen, `brainFullSpeedPower` (240) en `brainMaxDelayTicks` (240 = 12 s) voor I.M.T, `ramStickGb` (8), `ramGbPerTen` (64), `ssdGb` (200) en `blockMb` (2)
voor het geheugen. Let op: staat een getal al in je configbestand, dan geldt dat getal, ook als de standaard in een nieuwe
versie van de mod verandert (de standaard staat erboven bij "Default"). Een rack van voor 8 november (zes vakjes) wordt bij het laden netjes
ingedeeld; wat niet meer in een vakje past, valt eruit.

### Je basis beveiligen: zones (en inbreken met frags)
In Minecraft kan iedereen elk blok weghakken. Met een **zone** kunnen in je basis alleen jij en je
vrienden nog bouwen en breken. Om toch te kunnen inbreken (moeilijker, niet onmogelijk) zijn er de
**frags**: de Frag Grenade, de Sticky Frag Grenade en de **Remote Frag** (zie "Wapens" hieronder; tot 26 oktober
was dat C4).

**Een zone tekenen.** Een zone hoort bij je **beveiligingskern** en bestaat uit één of meer
**kubussen**, tot op het blok precies (een L-vorm, een toren die hoger is dan de rest...). Ze mogen
tot **500 blokken** van je kern liggen (opzij, omhoog en omlaag; tot 15 november 200); hooguit 48
(tot 4 november 16). Niet over de zone van een andere kern, en niet om een andere kern heen.

**Het bereik van een kern** (sinds 15 november). **Je zone bepaalt hoe ver je kern reikt**: wat bij
je kern hoort omdat het in zijn gebied staat (je robots en drones en hun verbinding, hun docks, de
training, je laserwanden: wie erdoor mag, en wie er vertrouwd is), hoort erbij zolang het **in je zone**
staat, tot 500 blokken ver. Apparaten aan een netwerkkabel of een Router (torentjes, camera's,
keycard-lezers, codepanelen, serverkasten) horen zoals altijd bij de kern aan het andere eind, waar ze
ook staan. Heeft je kern (nog) **geen zone**, dan reikt hij **200 blokken** ver, zoals vroeger; staat
er een andere kern zonder zone dichterbij, dan hoort die plek bij die kern. Teken dus een zone (met
Autoscan gaat dat snel) om je basis echt van jou te maken.
- **Kernen vlak bij elkaar** mag nu (tot 15 november moesten ze meer dan 400 blokken uit elkaar): zo
  bouwen twee vrienden hun basis naast elkaar.
- **Nooit in de zone van een andere kern**, ook niet als die zone **geen stroom** heeft ("This is inside
  the protected zone of ..."): anders haalde je de stroom weg en zette je je eigen kern in zijn basis.
  Ook niet in de zone van je eigen andere kern.
- **Nooit in een gebouw van DLA's** (een toren, een bunker, een wrak: "This is inside a building of
  DLA"). De toren en de bunker horen bij hun eigen kern, ook als je die gehackt hebt, en
  ook als jouw zone eroverheen ligt; een zone mag er niet overheen (duikt zo'n gebouw later op onder je
  zone, dan gaan die kubussen weg). Vlak ernaast mag alles: tot 15 november hield elke kern, ook die van de
  bunkers in de bergen, 400 blokken vrij.
- Een zone mag **niet om een andere kern heen** (dan kon die zijn eigen kern niet eens meer
  weghakken). Wie het eerst een zone tekent, heeft die plek.
- De getallen staan in `config/imttech.toml` onder `[security]`: `zoneRange` (500: hoe ver een zone mag
  liggen, ook voor de Autoscan) en `reachWithoutZone` (200: hoe ver een kern zonder zone reikt). Tot
  15 november was dat één getal, `zoneReach` (200). Maak je ze groter
  of kleiner, dan past alles zich meteen aan, ook terwijl het spel draait.
- Met de **Zone Marker** (recept: een redstonefakkel, een computerchip en een stok onder elkaar):
  **linksklik** op een blok = hoek 1, **rechtsklik** = hoek 2 (je ziet een oranje doos en hoe groot hij
  is), **sluipen + rechtsklik** = die doos wordt een kubus van je zone. **Sluipen + linksklik** in een
  kubus (twee keer) haalt hem weg. Met de marker in je hand zie je je zone altijd, met een nummer
  boven elke kubus.
- In de app **Zone** op de desktop van je kern (ook via SSH): een kaart van bovenaf, en per kubus de
  getallen van de twee hoeken (typen + Enter) en per kant een **−** en **+** om die kant één blok te
  verschuiven. **New box** zet een kubus van 7 × 5 × 7 waar je staat.
- **Autoscan** (sinds 4 november; de ping en de grot erbij sinds 15 november, hoofdstuk 116): de knop **Autoscan** in de
  app scant vanaf de kern (of vanaf waar jij staat, als je bij de kern bent); met de Zone Marker doe je **sluipen +
  rechtsklik zonder hoeken** om vanuit die kamer te scannen. Een **dichte bunker** wordt alle kamers die open met elkaar
  verbonden zijn, **plus 10 blokken** eromheen (de muren, de vloer, het plafond en wat erachter ligt, zo zit verborgen
  redstone er ook in; tot 15 november 3), als een stel kubussen. Een
  deur (ook een open deur), tapijt of een halve plaat houdt de scan tegen; een gat, een open hek, of een fakkel, bordje
  of knop in een gat niet.
  - **Is de kamer niet dicht**, dan zoekt de scan **waar** hij openligt en zet daar een **ping**: een tekstje boven het
    blok ("Opening: cave · 12 m"), door muren heen te zien en ook zonder bril, dichtbij een dun kader om het blok, en een
    stippellijn van de weg die de scan nam (zo zie je ook waar het lek heen gaat als de scan de opening niet precies
    vindt). **Roze** = een opening naar een grot, **rood** = een opening naar buiten, **paars** = waar een grot zelf de
    open lucht raakt. In de app staat de ping ook als kruisje op de kaart, met onderaan een vakje dat zegt wat er is. De
    ping blijft 5 minuten staan: lang genoeg om er vanaf de desktop naartoe te lopen en terug.
  - **Komt de opening in een grot uit**, dan mag je **de grot erbij nemen**: in de app met de knop **Include cave**; met
    de Zone Marker door **naar de ping te kijken** (of ernaast te klikken) en nog eens **sluipen + rechtsklik** te doen
    (een ingehouden klik telt niet, een andere klik is gewoon een nieuwe scan). De grot telt tot aan de open lucht en de
    rand van het bereik van je kern. **Een giga cave mag niet**: meer dan 150.000 blokken, of een scan die langer dan
    0,1 seconde zou duren (dan zou de server haperen); dan zegt hij "The cave is too big" en maak je de opening dicht.
    Zijn je kamers gewoon heel groot (meer dan 60.000 blokken, zonder grot), dan heet de knop **Scan bigger**.
  - **Sta je bij je gebouw** (een gebouwd blok naast je) en is de kamer niet dicht, dan krijg je zoals vroeger meteen
    **één doos** om alle aaneengesloten **gebouwde** blokken (alles wat geen natuur is: geen steen, aarde, zand, erts,
    bomen) met 10 blokken marge; de ping en de knop voor de grot komen erbij. Met de Zone Marker klik je daarvoor een blok
    van je gebouw aan.
  - **Undo** in de app (eerst "Sure?") zet je zone terug zoals hij voor je laatste Autoscan was: 5 minuten lang, en
    alleen als je de zone daarna niet zelf veranderde.
  - Nog eens scannen voegt alleen toe wat er nog niet in zat (een oude kubus die helemaal in een nieuwe valt, gaat weg).
    Een zone heeft hooguit 48 kubussen; vindt de scan er meer, dan voegt hij ze samen, maar nooit tot een kubus die de
    zone van een ander raakt. De scan **laadt nooit een stuk wereld** (dat laat de server haperen): wat niet geladen is,
    ziet hij niet, en dan zegt hij dat (via SSH van ver ziet hij alleen het stuk rond je kern). De getallen
    (`zoneScanMargin`, tot 15 november `zoneScanWall`; `zoneScanMax`, `zoneScanCaveMax`, `zoneScanCaveMillis`,
    `zoneScanPingSeconds`) staan onder `[security]`. De scan reikt even ver als je zone mag liggen: 500 blokken van je
    kern (`zoneRange`).
- Een **lange melding** onderaan de desktop staat sinds hoofdstuk 116 in een kader over de taakbalk, over hooguit drie
  regels, in plaats van links van je scherm af te lopen.

**Je zone blijft geladen** (sinds 15 november, hoofdstuk 120). Minecraft laat alleen de wereld rond de spelers draaien:
ben je ver weg, dan staat je basis stil. Een zone (met een eigenaar en minstens één kubus) blijft nu **geladen**, ook als
er niemand in de buurt is, ook als je offline bent, ook zonder stroom (zo laden je zonnepanelen je kern weer op) en ook na
een herstart van de server: je torentjes, generatoren, machines, serverkasten, robots en drones draaien gewoon door.
- Van elke kubus **de buitenste 10 blokken** niet (`zoneScanMargin`: de muur en de marge die de Autoscan om je kamers legt,
  geen basis), of minder als de kubus smaller is dan 21 blokken: dan blijft haar midden geladen. Een stuk wereld (een
  chunk: 16 × 16 blokken, de hele hoogte) blijft geladen als er een plek van een kubus in ligt die meer dan die rand binnen
  je zone ligt; kubussen die tegen elkaar liggen tellen samen, dus de naad tussen twee kamers blijft geladen. Elk blok van
  je zone ligt zo in een geladen stuk of er direct naast; in een stuk ernaast werken blokken zoals torentjes en generatoren
  ook, alleen robots en drones staan daar stil. Ook een zone die de Autoscan maakte vóór hoofdstuk 117 (15 november, toen 3 blokken
  rand) houdt zo al haar kamers; scan je haar opnieuw, dan blijven ook de randen van je kamers helemaal geladen.
- Ook het stuk wereld van je **kern** zelf (ook als die ver buiten je zone staat), en de stukken waar zijn
  **netwerkkabels** door lopen: zo vinden de apparaten in je zone hun kern, ook over een lange kabel.
- Gewassen groeien er niet van, en er komen geen monsters door: alleen wat er staat en rondloopt, draait.
- In de app **Zone** zie je op de kaart welke stukken geladen blijven (zacht groen onder je kubussen), met linksonder in de
  kaart hoeveel ("12 chunks kept loaded").
- Hooguit **256 stukken** per zone, die het dichtst bij je kern eerst (`zoneChunkLoadingMax`); met
  `zoneChunkLoading = false` onder `[security]` staat het uit.

**Wie mag wat.** In een zone mogen alleen **jij en je vertrouwde spelers** (de app Access)
blokken plaatsen en breken; in creative mag iedereen. Een vreemde kan er niets breken of neerzetten;
hij ziet dan "Protected zone". Wel mag iedereen **ladders, scaffolding, klimplanten, fakkels en
lantaarns** plaatsen en weer weghalen (klimmen kan in het echt ook), en natuurlijk een Remote Frag of Remote EMP, en een Hacking Laptop op de kern om hem te hacken (sinds 21 november; die laptop mag ook iedereen er weer af halen).
Ook mag iedereen
een **emmer leeggieten of vullen, maar alleen op de grond** (niet tegen een muur: zo klim je niet met
water omhoog), **vuur aansteken**, een **bijl of schoffel** op een blok gebruiken, en **stroomkabels
leggen of knippen** (verstop je kabels dus in een muur of vloer). Een pad maken met een schep en
beendermeel mogen niet. Al de rest is gewoon
bruikbaar, net als in het echt: wie binnen is, kan kisten openen, deuren gebruiken en stelen. Een
houten deur is dus geen slot; een ijzeren deur met een keycard-lezer of codepaneel buiten wel.

**Geen naamtag in een zone** (sinds 12 november). Sta je in een zone die beschermt (met stroom), dan ziet niemand je naam
boven je hoofd, behalve wie er mag bouwen: de eigenaar en zijn vertrouwde spelers (en wie in creative speelt).
Zo vindt een vreemde je basis niet meer aan een naam die door de muren schijnt; de eigenaar en zijn vrienden zien wel de
naam van een indringer. Buiten de zone, of als de zone geen stroom heeft, zie je iedereen gewoon. De lijst met spelers
(Tab) blijft zoals hij is.

**Wat er nog meer doorkomt.** Een frag komt altijd door een zone (zie "Inbreken met frags" hieronder). **TNT** en
de raketten van het **satellietbombardement** ook, maar zwak: ze werken in een zone met breekpunten zoals een frag
(TNT 3, een satellietraket 6, een frag 8). TNT naast een
houten muur breekt er een plank uit; een stenen muur krijgt barsten en breekt pas na drie TNT op
dezelfde plek. Creepers, vuurballen en andere explosies breken geen blokken van een zone (je eigen
TNT in je eigen zone wel gewoon). Vuur brandt ze niet weg en lava steekt ze niet aan; een
zuiger van buiten duwt of trekt er niets in of uit; monsters (endermen, withers, ravagers, zombies
bij deuren) en raiddrones breken er niets.

**De rand.** Alleen jij en je vertrouwde spelers uit Access zien de rand van de zone **door de I.M.T-bril**
(net als de kabels: je ziet alleen je eigen): doorzichtige
blauwe wanden met een raster, tot zo'n 48 blokken ver (rood als de zone geen stroom heeft). Zonder
bril zie je hem niet, en een vreemde ziet hem nooit, ook niet als hij in hetzelfde scoreboard-team zit.

**Teams tellen niet mee** (sinds 14 november). Vroeger was iedereen in het scoreboard-team van de eigenaar
(`/team`) ook een vriend van zijn basis. Maar op een server met rangen of een mod voor de spelerslijst zitten
spelers vaak allemaal in één team, en dan kon iedereen in elke zone hakken, de rand zien, en lieten de torentjes,
de koepel en de drones van de kern iedereen met rust. Nu zijn vrienden alleen de spelers die je in de app
**Access** van je kern zet. Gebruik je `/team` wel bewust voor je vrienden, zet dan `rules.teamsAreFriends = true`
in `config/imttech.toml`: dan mogen teamgenoten weer bouwen en laten je verdedigingen ze met rust (de rand zien ze
ook dan niet). Aan/uit voor jezelf: **G > Information > Zone
border** (of een eigen toets). De oranje doos van de Zone Marker zie je ook zonder bril.

**Stroom.** Een zone kost stroom bovenop de kern: 1 per 2000 blokken, om de twee seconden. Zonder
stroom staat de zone uit (I.M.T waarschuwt je). Zet je generatoren en kabels dus **in** je zone,
anders kan een inbreker ze van buitenaf kapotmaken. Wie je kern hackt, krijgt ook je zone.

**Je kern weghakken.** Hak je je beveiligingskern weg (met een diamanten houweel), dan neemt hij
**alles** mee: wachtwoord, bestanden en notities, logboek, keycards, diagrammen, vertrouwde spelers,
de knoppen van de desktop, zijn zone en de backups die op dit datacenter stonden. In de tooltip zie
je welke kern het is. Zet hem terug en alles is er weer, met hetzelfde IP als dat nog vrij is (je keycards
werken sowieso nog: die kennen het verborgen vaste nummer van je kern). Op een andere plek blijft van de zone over wat in het nieuwe gebied past. Ook in
creative valt hij eruit. Een kern die een ander weghaalt of opblaast, blijft van jou en houdt jouw
wachtwoord: de dief moet hem nog steeds hacken. De DLA Tower die nog van niemand is, valt als een
nieuwe kern.

**Inbreken met frags.** C4 bestaat niet meer (26 oktober): in de plaats kwam de **Remote Frag** (zie "Wapens"
hieronder). Je plakt hem op een vloer, muur of plafond, ook in de zone van een ander, en laat hem van ver afgaan met
je **Frag Trigger**.
- **Sterke muren kosten meer frags**: hout, glas en aarde vliegen er meteen uit, één frag blaast een blok steen of
  baksteen uit een muur (een tweede ernaast of erboven maakt er een gat van waar je door kunt), obsidiaan breekt pas
  na vier frags op dezelfde plek, de beveiligingskern na acht. Wat niet breekt krijgt **barsten** (de volgende klap
  telt erbij op). Op obsidiaan zie je die barsten bijna niet. Een andere Remote Frag in de klap gaat ook af.
- **Barsten** blijven tot je ze herstelt: zie hieronder.
- **Ontmantelen**: met een **schaar** (rechtsklik) knip je de draad door: hij valt eruit, en jij hebt hem. Kapotslaan
  kan niet. Met **sneak + rechtsklik met een lege hand** haal je hem eraf terwijl hij **scherp** blijft (hoofdstuk 69):
  hij blijft van wie hem plakte en aan diens trigger. Hang hem ergens anders op (bij de aanvaller bijvoorbeeld) en zijn
  eigen knop laat hem daar afgaan. Maar drukt hij terwijl jij hem nog bij je hebt, dan gaat hij bij jou af.
- **Alarm**: plakt iemand een Remote Frag op jouw zone, dan zegt I.M.T waar (niet wie), en jij en je vrienden zien
  een knipperend rood bordje "FRAG!" tot hij weg is. Hoeveel er ontploft is, staat in het logboek van je kern. Was je
  offline, dan vertelt I.M.T het als je weer inlogt.

Alle getallen staan in `config/imttech.toml` onder `[breach]` (hoe sterk blokken zijn), `[weapons]` (hoe sterk een
frag is) en `[security]` (wat een zone aan stroom kost onder `[power]`). Had je zelf getallen onder `[c4]` veranderd:
die zijn weg, de sterktes van blokken staan nu onder `[breach]`.

### Barsten herstellen
Wat een klap niet kapotmaakt, krijgt **barsten**: van een frag, en in een zone ook van TNT en de satelliet.
Die barsten genezen niet vanzelf, ook niet na een herstart, en de volgende klap telt erbij op. Je
herstelt een muur op twee manieren:

- **Opvullen** met **Repair Paste** (twee klei, zand en grind = 4 pasta, zonder vaste vorm):
  rechtsklik op het blok met barsten. De barsten zijn weg, maar het blok is daarna wel 15% zwakker,
  elke keer opnieuw: 85%, 70%, ... nooit minder dan 40%. Onderaan zie je hoe sterk het nog is. In de
  zone van een ander kan dat niet (anders kon een inbreker een muur met wat TNT en pasta steeds
  zwakker maken).
- **Vervangen**: hak het blok weg en zet er een nieuw in, dat is weer helemaal sterk. Wat je weghakt,
  wordt een **gebarsten blok** ("Cracked Stone Bricks": het blok met barsten erover). Steen geeft zo
  gebarsten steen, geen keien. Wat een frag of TNT kapotmaakt, valt eruit zoals altijd.

Van een gebarsten blok maak je weer een nieuw blok, met twee machines op netstroom (via kabels of
direct tegen een generator). Elk heeft een vakje erin, een vakje eruit en een pijl die vol loopt:

- De **Crusher** (ijzer, een slijpsteen, een computerchip en een zuiger) maakt van een gebarsten blok
  **poeder** in de kleur van het blok. Hij maalt ook **buskruit**: 1 buskruit = 10 **Crushed Gunpowder**, voor de
  9mm-patronen op de Reloading Bench (zie "Patronen en de Reloading Bench"), en **koper**: 1 koperstaaf = 3
  **Copper Wire**, voor de kabels (zie "Stroom en kabels").
- De **Compactor** (ijzer, een aambeeld, twee zuigers en een computerchip) perst dat poeder tot een
  **volledig nieuw blok** van hetzelfde soort, zonder barsten en weer helemaal sterk.

Allebei doen ze 5 seconden over één blok en gebruiken ze dan 40 FE per tick. Trechters doen er van
boven of opzij iets in en halen het er van onder uit, zoals bij een oven. Alle getallen staan in
`config/imttech.toml` onder `[repair]` (de stroom van de machines onder `[power]`).

### Blokken verstevigen: de Block Reinforcer
Een mooie basis van kwarts, hout of glas is tegen frags zo zwak als papier. Met de **Block Reinforcer**
(drie ijzer, een obsidiaan en een computerchip) maak je elk blok **zo sterk als obsidiaan** (20
breekpunten, dus drie frags), zonder dat het er anders uitziet:

- **Rechtsklik** op een blok: verstevigd. Het kost één **Reinforcement Plate** (twee ijzer en een
  obsidiaan = vier platen) uit je rugzak.
- **Sluipen + rechtsklik**: de **hele muur** van dat blok in één keer (alle aaneengesloten blokken van
  dezelfde soort, tot 64), zolang je platen hebt. Onderaan staat hoeveel er verstevigd zijn en hoeveel
  platen je nog hebt.
- Alleen waar je **mag bouwen**: in de zone van een ander niet.
- Met je **bril op** en de Block Reinforcer in je hand zie je een dun staalblauw randje om elk verstevigd
  blok (tot 24 blokken ver). Zonder bril, of met iets anders in je hand, zie je niets: zo weet een
  inbreker niet welke muur de sterke is.
- Barsten en plamuurbeurten tellen gewoon mee (verstevigd en twee keer geplamuurd = 70% van 20). Komt
  er een ander blok te staan, dan is de versteviging weg.
- De plaat **blijft bij zijn blok** als het verplaatst: een zuiger of kleefzuiger die het duwt of trekt
  (een piston door van verstevigde blokken blijft verstevigd), een zuiger die zelf geduwd wordt of
  inschuift, en zand of grind dat valt. Barsten gaan mee. Klik je met de Block Reinforcer op de kop van
  een uitgeschoven zuiger, dan verstevig je de zuiger zelf (en is zijn kop ook sterk).
- **Weghakken**: valt het blok zelf eruit, dan is het een **verstevigd blok** (in de tooltip staat
  "Reinforced"); zet je het weer neer, dan is het meteen verstevigd (in de zone van een ander mag dat
  niet, en dan hou je je blok). Valt er iets anders uit (steen geeft keien, glas zonder zijdezacht niets,
  verkeerd gereedschap niets, een blok met barsten een gebarsten blok), dan krijg je de Reinforcement
  Plate terug, en zet je een verstevigde plaat steen op een verstevigde plaat steen, dan ook (er past er
  maar één op een blok). Een frag of TNT die het blok opblaast, maakt de plaat mee kapot.

De getallen staan in `config/imttech.toml` onder `[breach]` (`reinforced` en `reinforcerWall`).

### Inbreken: lezers, panelen en laserzenders hacken, en zakkenrollen
**Uitleg in het spel.** How it works (hoofdstuk 63) heeft een eigen kopje **Breach** met een animatie per manier
van inbreken: frags, de stroom eraf, langs torentjes en camera's, langs bewakers, de Bypass Kit (lezer, trigger,
codepaneel, laserpoort), een keycard stelen, inloggen met een wachtwoord, de hack van een kern (twee animaties:
recon en breach, search en override), een pc kraken, een signaal opvangen en de e-chest hack. De minigames
van de laserpoort en het zakkenrollen zie je op het echte scherm, dat zichzelf speelt.
**De hack gebruikt de gegevens van de kern zelf** (versie 2.33): de poort, de bewaker, de bestanden, de valstrikken en de
apparaten zijn die van de kern, en het wachtwoord in de geheugendump is het echte. De kern bewaart het daarom leesbaar; bij
het kiezen staat een waarschuwing in Settings. Elk fout woord uit de dump komt in het logboek (geen melding aan de eigenaar:
schrijf zelf een script met `when logged:`).

Geen kaart en geen code? Dan kun je een **keycardlezer**, een **codepaneel** of een **laserzender** van
iemand anders hacken met de **Bypass Kit** (zonder vaste vorm: een computerchip, een schaar, glowstonestof,
redstone en ijzer). Rechtsklik ermee op de lezer, het paneel of de zender; de kit gaat 16 keer mee. Het
spel loopt door terwijl je hackt (torentjes schieten gewoon op je). **Weggaan is mislukken** (hoofdstuk 139): zodra
een hack loopt (bij een lezer: zodra je een groep koos; bij een paneel en een laserzender: meteen), laat Esc, weglopen,
doodgaan of uitloggen het alarm afgaan, net als wanneer de tijd om is. Het scherm sluiten en opnieuw beginnen met een
volle klok kan dus niet meer. Alleen bij een lezer kun je nog vrij weg zolang je geen groep gekozen hebt.
Hangt een lezer of paneel niet aan een draaiende server, dan valt er niets te bedotten (en kost het niets).

**Een keycardlezer: het stroomcircuit, in de lezer zelf** (sinds hoofdstuk 171). Klik met de kit op de
lezer: het deksel gaat open en je camera zoomt in, zoals bij het codepaneel; wie in de buurt staat, ziet
alles live op het blok. Eerst kies je van welke **groep** van dat netwerk je een kaart namaakt: je ziet
de groepen van de eigenaar als een boom (heeft hij er geen, dan maak je een kaart zonder groep). Het
raster is altijd 8 bij 6, met 40 seconden en 3 ALARM-punten: een printplaat met echte draden in rood,
geel, blauw en groen, rechtop in de lezer. **Linksklik** draait een stukje rechtsom, **rechtsklik**
linksom. Waar het signaal van **CARD** (onderaan) loopt, branden lampjes; leid het naar **ACCEPT**
(bovenaan). Raakt het een rood **ALARM**-punt, dan knippert het bord rood en heb je 1 seconde om dat
stukje weg te draaien. Heb je een **Reader Receiver** bij je, dan is er ook een geel aansluitpunt
**RECEIVER**, en moet het signaal daar ook naartoe. Komt het signaal bij ACCEPT, dan leest de lezer een
**geldige kaart van de groep die je koos**, en hij **blijft gekraakt**: in een hoek van de voorkant zit nu
een verborgen knop (je scherm zegt welke hoek). Wie die hoek vindt (sneak + rechtsklik), laat de lezer
opnieuw een kaart van die groep lezen, zo vaak hij wil (hooguit eens per seconde), ook een ander. Zit de
Receiver erin, klik dan met een **Reader Remote** op de lezer om hem te koppelen: daarna opent de Remote
hem van ver weg (tot 128 blokken, zoals de Frag Trigger; sneak + rechtsklik zegt aan hoeveel lezers hij
hangt). De eigenaar merkt het aan een kaartnummer in zijn logboek dat niet in zijn Keycards-app staat,
aan "tampered" in Devices, en aan de lezer zelf: het deksel sluit niet meer (een groene spleet, een geel
draadje, af en toe een vonkje). Hij **repareert** hem met een Bypass Kit: dezelfde lezer, maar nu leidt
hij het signaal weer van CARD naar ACCEPT zonder de oranje **TRIGGER** te raken, zonder klok en zonder
alarm. Daarna werken de knop en de Remote niet meer, en valt de Receiver eruit. Een gekraakte lezer die
je weghakt, blijft gekraakt; een lezer die al gekraakt is, kan een ander niet nog eens kraken. Wat er dan gebeurt, beslist het diagram van de eigenaar,
zoals bij een echte kaart. Die kaart heeft wel een verzonnen nummer: de eigenaar ziet in zijn
logboek een nummer dat niet in zijn app Keycards staat (niet wie het was: dat zegt een lezer nooit), en wie heel
voorzichtig is, laat zijn diagram
ook op `card.number` letten.

**Een codepaneel: vingerafdrukken, op het paneel zelf** (sinds hoofdstuk 170). Klik met de kit op het
paneel: je camera zoomt in tot het paneel je beeld vult. Je kijkt naar het echte blok, en wie in de buurt
staat, ziet hetzelfde op gewone grootte. Houd de muisknop ingedrukt en veeg poeder over de toetsen. Op de
cijfers van de code verschijnen afdrukken; een cijfer dat vaker in de code zit, heeft er meer. Het stof en
de afdrukken blijven vijf minuten op het paneel liggen, voor iedereen zichtbaar. Links staat hoe lang de
code is. Zijn alle tien cijfers gestoft, dan raad je **de volgorde**: klik de cijfers op de toetsen (of
typ ze; alleen cijfers met afdrukken tellen) en druk OK (of Enter; Backspace is C). Je hoort één klik per
cijfer op de goede plek, en rechts zie je je pogingen ("2 right") en hoeveel volgordes er nog kunnen. Je
hebt de lengte van de code + 2 pogingen. Goed geraden: de kit tikt de code echt in (de toetsen lichten na
elkaar op), en je weet hem voortaan. Esc voor je begon te stoffen kost niets; daarna is het het alarm.
De kit kraakt de code die in het diagram van het paneel staat (`if code == "..."`); staat er geen,
dan valt er niets te kraken.

**Mislukt** (ALARM, de tijd is om, of geen pogingen meer): het lampje wordt rood, het alarm gaat af
("Someone is tampering with Lab door", met je naam), I.M.T waarschuwt de eigenaar, de beveiliging
jaagt op je, en dat apparaat laat jou een minuut niet meer proberen.

**Een laserzender: draden doorknippen.** Je schroeft de zender open, en binnenin is het donker: links
de stekkers (1, 2, 3...), rechts waar elke draad heen gaat (de **LENS**, en verder dingen als ALARM, LAMP
of FAN), en daartussen een kluwen van draden die elkaar kruisen. Alleen waar je muis is, licht het op
(een zaklamp): volg de draad van de LENS terug naar zijn stekker. Kies die stekker (klik erop, of de
toetsen 1 tot 8) en knip (**CUT**, of Enter). Je kunt maar één keer knippen. Hoe groter de laserpoort,
hoe moeilijker: een zender alleen heeft 4 draden en 40 seconden, elke zender erbij een draad meer en 5
seconden meer, tot 8 draden en 60 seconden. Elke laserzender mag, ook een zonder beveiligingskern.
- **De goede draad**: de **hele laserpoort** (alle zenders die eraan vastzitten) valt uit en blijft uit,
  ook met redstone erop, tot iemand die hem mag instellen in zijn scherm op **Repair wires** drukt (dat
  kost een Computer Chip). Het gaat stil: geen alarm. Wel vonkt de zender, en zegt de app Devices "cut
  wires". Let op: een zender aan de overkant die terugkijkt, is een eigen poort; die moet je ook knippen.
  **Kapot blijft kapot**: hak je een doorgeknipte zender weg, dan valt hij eruit met in rood "Wires cut"
  (hij stapelt niet met hele zenders). Zet je hem weer neer, dan is hij nog kapot, en tegen een werkende
  poort gaat die hele poort uit. Alleen Repair wires maakt hem weer heel.
- **Een verkeerde draad**: een schok (2 hartjes), de poort gaat **5 minuten op slot** (voor iedereen), en
  hoort hij bij een kern, dan gaat het alarm af ("Someone is tampering with a laser gate at ...", met je
  naam). Ben je te laat, dan ook (maar zonder schok).

**Zakkenrollen.** Sluip (Shift) met een **lege hand** achter iemand en rechtsklik op hem: zijn zak
gaat open. Zijn keycards liggen omgekeerd tussen rommel (een touwtje, een papiertje, een muntje...).
Sleep de rommel opzij en trek een kaart naar boven, uit de zak: hij draait om, je ziet welke het is,
en hij is van jou (de kaart in zijn hand zit niet in een zak; de kaart aan zijn nek wel, sinds 12 november, die zit
tussen de andere). Maar pas op voor de meter **NOTICED**:
elke beweging laat hem oplopen, snel slepen veel meer dan rustig; hou je even stil, dan zakt hij weer.
Is hij vol, of draait de ander zich om en ziet hij je, dan ben je **betrapt**: hij krijgt een melding
met je naam, en jij licht 10 seconden op. Loopt hij weg, dan houdt het gewoon op. Lukt het, dan merkt
hij niets, tot hij in zijn rugzak kijkt. Bij dezelfde speler moet je daarna 30 seconden wachten. Een
gestolen kaart blokkeert de eigenaar in de app Keycards; tot dan opent hij alles wat die kaart opent (een lezer
weet niet wie de kaart vasthoudt). Op een server kan zakkenrollen uit:
`rules.pickpocketAllowed = false` in `config/imttech.toml`. De tijden en het bereik staan in
hetzelfde bestand onder `[bypass]`, net als het aantal draden en de tijd van een laserzender, hoe lang
hij op slot gaat, de schok en hoeveel chips herstellen kost.

### Scanners, skimmer, bewegingssensor en de Proximity Mine (hoofdstuk 144)

**Proximity Mine.** Een platte schijf die je op de grond legt (recept: een Frag Grenade en een stenen drukplaat). Na 3 seconden is hij scherp en gaat hij af als een frag voor wie binnen 1,5 blok komt. Voor wie, stel je in met sneak + rechtsklik met een lege hand (alleen wie hem neerzette of in de basis vertrouwd is): vreemden (de standaard: niet jij en niet wie in de basis vertrouwd is), iedereen behalve jij, iedereen, of alleen jij.

**Vingerscanner en oogscanner.** Een lezer die een speler herkent in plaats van een kaart. Raak hem aan met een lege hand. De eerste scan door wie hem mag instellen schrijft die persoon in; daarna schrijf je iemand in of uit met een Name Tag met zijn naam erop (rechtsklik op de scanner). In je diagram is het een kaart: `when keycard("Lab scanner")` en dan `if card.valid` (de scanner kent je). In het logboek staat wie de scanner dacht te zien. Alles wat bij een lezer kan (een naam geven, stroom, EMP, de Bypass Kit) werkt ook op een scanner.

**Nagemaakte afdruk en oog.** Rechtsklik met een Fake Fingerprint of Fake Eye op een speler om hem te kopiëren (een oog alleen van iemand die jou aankijkt). Gebruik hem daarna op een scanner van dezelfde soort: die denkt dat jij die speler bent. Drie keer te gebruiken.

**Card Skimmer.** Rechtsklik op een keycardlezer: hij luistert en onthoudt de eerstvolgende kaart die daar gelezen wordt. Rechtsklik daarna in de lucht voor een kopie met hetzelfde nummer; die werkt tot de echte kaart geblokkeerd wordt (app Keycards). Na een herstart van de server luistert hij niet meer.

**Motion Sensor.** Een lezer die niemand aanraakt. Hij ziet wie er binnen 8 blokken beweegt (niet door muren, niet als je sluipt). Je diagram krijgt `when keycard("naam")`, met `card.valid` als die speler in deze basis vertrouwd is. Een vreemde is dus ongeldig: zet er een alarm op.

**Moeilijker inbreken.** De basis hacking kit is zwaarder gemaakt: 30 seconden voor het circuit (was 40), 4 ALARM-punten (was 3), minder uitstel bij het alarm, 1 extra poging bij de code (was 2) en 120 seconden buitengesloten na een mislukte hack (was 60). Alles staat onder `[bypass]` in `imttech.toml`.

Zie ook de animaties in How it works (W op een item): Scanners, skimmer and motion sensor, en Proximity Mine.

### Handboeien: iemand vangen en meenemen
Met **Handcuffs** (vier ijzer en een ketting) neem je een speler, een DLA-soldaat of een guard robot
gevangen:

- **Alleen via zijn rug** (6 november): sta je voor hem, dan lukt het niet ("You can only cuff someone from
  behind"). **Rechtsklik vasthouden** op hem, ongeveer twee seconden (onderaan telt het af). Is hij **weerloos**, dan
  gaan de boeien meteen om: verblind door een flashbang, in slaap, bijna dood (minder dan een kwart van
  zijn leven), of een robot die neerligt (Ion Blaster of EMP). Eén paar boeien per persoon.
- **Geboeid** kan hij niets met zijn handen: geen items gebruiken, niet hakken of bouwen, geen kisten (die
  gaan meteen weer dicht), niet slaan, niet eten, niets weggooien. Hij loopt op halve snelheid en kan
  niet sprinten. Een robot stopt zijn programma en staat stil (in de app Robots: **Handcuffed**); een
  soldaat doet niets meer. Zijn handen zitten met de boeien **op zijn rug** (6 november).
- **Meenemen**: wie hem boeit, houdt hem meteen vast: jij houdt de boeien met twee handen vooruit, een korte
  ketting loopt naar zijn polsen, en hij staat **recht vóór je** (ruim een blok, `holdDistance`) met zijn gezicht
  naar voren en zijn rug naar jou, en komt precies mee als je loopt of draait, geen lijn met speling.
  Raakt hij toch ver weg (een klap, een val), dan staat hij meteen weer voor je; verder dan 10 blokken ben
  je hem kwijt (hij blijft wel geboeid). **Rechtsklik** op hem met de boeien in je hand: loslaten, of weer
  vastpakken.
- **Los**: met een **Handcuff Key** (een ijzeren nugget op een ijzeren staaf) op hem; jij krijgt de boeien
  terug. Of hij worstelt zich los: **30 seconden sluipen** (onderaan zie je het aftellen; stop je, dan loopt
  het terug). Dan zijn de boeien kapot. Een soldaat die niemand vasthoudt, wurmt zich na die 30 seconden
  ook los; een robot nooit.
- Na opnieuw inloggen ben je nog geboeid; ga je dood, dan vallen de boeien op de grond. Wie in creative is,
  kun je niet boeien.

De getallen staan in `config/imttech.toml` onder `[handcuffs]` (`holdSeconds`, `struggleSeconds`, `holdDistance`,
`letGo`, `slow`, `weakHealth`, `reach`).

### Guard robots: bouwen, laden, aan en uit
Een **guard robot** stel je zelf samen uit een **hoofd**, een **lijf**, **armen** en **benen**, elk in
een van vier stijlen (in de sfeer van Star Wars, maar zonder "droid", dat is een merk):

| Stijl | Hoe hij eruitziet |
|---|---|
| **Commando** | donkergrijs en gepantserd, een rond hoofd met één oranjerood oog |
| **Trainer** | wit en rond, met een lichtblauw vizier en lichtblauwe lampjes |
| **Battle** | mager en zandkleurig, een smalle schedel met een lange snuit, een rugzak |
| **Super Battle** | donker blauwgrijs, een enorme borst met het hoofd erin, dikke onderarmen met een blaster |

Je mag ze mengen: een Commando-hoofd op een Super Battle-lijf kan gewoon. Elk onderdeel doet een beetje
iets anders (beweeg over het item, dan zie je de getallen): **het lijf** geeft leven, pantser en de
grootte van de batterij (Super Battle het meest), **de benen** de snelheid (Commando het snelst),
**de armen** hoe snel hij straks schiet, en **het hoofd** hoe ver zijn Scan straks kijkt (Commando 30 blokken,
Trainer en Super Battle 26, Battle 22; elk hoofd kijkt naar de hele voorkant, ook omhoog en omlaag, maar nooit achter
zich). Alle getallen staan in `config/imttech.toml` onder `[robots]`.

**Bouwen.** Je hebt de 16 onderdelen (recepten: ijzer plus de stof van de stijl: grijze kleurstof voor
Commando, witte voor Trainer, koper voor Battle, een ijzerblok voor Super Battle; een hoofd heeft ook
een Computer Chip en een glasruit), een **Robot Circuit Board** (het brein, met 8 pinnen voor modules die
je later soldeert) en een **Robot Assembler**. Leg in het scherm van de assembler links de vier
onderdelen (elk vakje neemt alleen zijn eigen soort) en rechts de printplaat: in het midden draait de
robot zoals hij wordt. **Assemble** maakt er een **Guard Robot**-item van. **Take apart** (met de robot
in het robotvakje en de andere vakjes leeg) geeft alles terug, ook de printplaat met wat erop zit. Een
beschadigde robot gaat niet uit elkaar: repareer hem eerst (zie "Repareren" hieronder).

**Neerzetten en laden.** Rechtsklik met het robot-item op een blok: de robot staat erop, met zijn
gezicht naar jou, en jij bent zijn eigenaar. Hij krijgt een naam ("Guard 1", "Guard 2"...); in je code
noem je hem straks zo, daarom heeft elke robot van jou een andere naam. Beter: zet hem op een **Robot
Dock** (een laadplaat met een paal; recept: een kabel, ijzer en een redstoneblok). Dat dock is dan zijn
thuis. Hangt het dock aan het stroomnet (een kabel of een generator ernaast), dan laadt hij daar zijn
batterij; je hoort dan een heel zacht zoemen (hoe hard: de balk I.M.T Technology in Opties > Muziek & geluid). Een nieuwe
robot staat **uit**.

**Aan en uit.** Sneak + rechtsklik met een lege hand op de robot opent zijn scherm (als jij hem
neerzette, of als je vertrouwd bent in die basis, zoals bij de laserzender): naam en toestand
(**Active**, **Standby** of **No power**), zijn onderdelen, zijn leven (**Health**), de batterij, zijn dock,
**Rename**, **Switch on/off** en **Pick up** (hij wordt weer een item, met alles erop, ook de batterij en zijn
schade). Aan in
zijn dock: hij hoort je (twee piepjes), zijn lichtjes gaan aan en hij stapt twee blokken naar voren.
Uit: hij loopt terug naar zijn dock, gaat er precies in staan en laadt. Aan gebruikt hij stroom (lopend
meer); is de batterij leeg, dan valt hij stil tot hij weer op zijn dock staat. Zolang hij nog geen
programma heeft, staat hij gewoon en kijkt hij rond; programma's, modules en schieten komen later.

**De app Robots.** Op de desktop van je beveiligingskern zie je de robots in het gebied van die kern,
in een tabel (sinds 19 oktober): per robot één regel met zijn naam, robot of drone, toestand, batterij,
programma en squad. Klik een robot aan: onderaan staat waar hij is en of hij een dock heeft, en zijn
knoppen staan naast elkaar (Rename, Switch on/off, Squad, Program, en rechts Delete). Zo zet je ze aan en
uit en geef je ze een andere naam (ook op afstand). Een robot in een stuk wereld dat niet geladen is,
staat er grijs bij ("far away"); dan werken alleen Program en Delete.

**Een robot weghalen.** Pak hem op (Pick up) of laat hem kapotgaan: dan is hij meteen uit je lijst. Een
robot die er niet meer is (bijvoorbeeld een robot die je vóór 18 oktober oppakte: die bleef per ongeluk
in de lijst staan), verdwijnt vanzelf uit de lijst zodra het stuk wereld waar hij stond geladen is; het
logboek van je kern zegt dan "Guard 3 no longer exists, so it was taken off the list". Een robot die
grijs "far away" staat, heeft de knop **Delete**: klik, dan staat er **Sure?**, en klik nog eens. Hij
gaat uit de lijst (met een programma of opdracht die op hem wachtte). Bestond hij toch nog, dan komt hij
vanzelf terug zodra hij weer geladen is; heeft intussen een andere robot zijn naam, dan krijgt hij een
nieuwe ("Guard 3"). Een robot die er gewoon is, kun je niet met Delete weghalen: pak hem dan op.

**Repareren.** Een robot herstelt **nooit vanzelf**, ook niet op zijn dock. **Rechtsklik met ijzer** (als je
hem mag instellen): elke staaf geeft hem 4 leven terug (`repairPerIngot` onder `[robots]`), en er gaan niet meer
staven uit je hand dan nodig. Je hoort een zoem, ziet vonkjes, en onderaan je scherm staat hoe heel hij nu is
("Guard 1 repaired: 13/20 health"). Hoeveel schade hij heeft, zie je in zijn scherm aan de balk **Health**.
Oppakken maakt hem niet heel: het item onthoudt zijn schade (beweeg erover: "Damaged: 30% health").

Gaat een robot echt kapot (zijn leven is op), dan blijft elk onderdeel met een kans heel
(`partSurviveChance`, standaard de helft) en valt het op de grond. Je torentjes laten robots met rust.

### Modules solderen
Wat een robot kan, soldeer je op zijn **printplaat**: 8 genummerde pinnen. Er zijn acht **modules**:
**Scan** (ziet hij iemand?), **Distance** (hoe ver tot wat voor hem staat), **Face Recognition** (wie
hij ziet), **Pathfinding** (naar een plek lopen), **Laser**, **Gun**, **Solar Panel** (laden in de zon)
en **Camera** (door zijn ogen kijken). Elk recept: een Computer Chip, twee redstone en iets dat erbij past.
Hoe je ze in je code noemt (`scanPin = pin(1)`) staat hieronder bij "Robots programmeren", wat ze doen bij
"Zien en schieten". Je ziet ze wel al op de robot (een schoteltje op zijn hoofd, een laser op zijn
arm...).

**Solderen.** Je hebt een **Soldering Iron** nodig (ijzer, blazepoeder en een stok; ergens in je rugzak
is genoeg; hij slijt). Zet de robot **uit**, open zijn scherm (sneak + rechtsklik) en druk op **Board**.
Sleep een module van onderaan op een lege pin en **houd de muis ingedrukt**: boven de pin loopt een
hittebalk op. Laat los in het **groene vak**. Te vroeg: het soldeer pakt niet (de module blijft bij
jou, opnieuw proberen). Te laat: de module zit erop, maar het soldeer is vaak naar de pin ernaast
gelopen: een **soldeerbrug**. Dat zegt niemand je; je ziet alleen een dun zilveren streepje tussen
twee pinnen. Met **Inspect** zie je bruggen duidelijk (roze), en of aanzetten nu kortsluiting geeft.
**Rechtsklik** op een pin = lossolderen: de module komt terug en de bruggen aan die pin gaan weg.

**Kortsluiting.** Zolang de robot uit staat, kan een brug geen kwaad. Zet je hem aan met een brug aan
een module, dan krijg je **kortsluiting**: vonken, rook en een knal, de modules op die pinnen worden
**Burnt Modules** (die doen niets meer; lossolderen en een nieuwe erop), en met een kans van 1 op 4
brandt de hele robot af. Hij blijft uit; I.M.T vertelt het de eigenaar, en het logboek van de kern
krijgt een regel. Een brug tussen twee lege pinnen doet niets. De getallen van het spelletje staan in
`config/imttech.toml` onder `[robots]` (`solderCold`, `solderHot`, `bridgeChanceGood`,
`bridgeChanceHot`, `burnChance`).

### Robots programmeren
Een guard robot doet wat zijn **programma** zegt. Dat maak je in de app **Logic** op de desktop, net als een
diagram voor je server: druk op **+** en kies **Robot program** (een robotprogramma heeft een geel **R** in de
lijst). Code of blokjes, allebei kan. Een robotprogramma staat op de SSD's van je server, maar draait op de
robot zelf. Een voorbeeld:

```
scanPin = pin(1)

when started:
    while true:
        if robot.battery < 20:
            charge()
        forward(4)
        turn_right()
        send("corner")
        if read(scanPin):
            send("intruder")

when ordered("attack"):
    goto(order.x, order.y, order.z)
```

**Wat een robot kan.**
- `when started:` begint als hij aangaat (stapt hij uit zijn dock, dan als hij eruit is); `when every(10):`
  werkt ook, en loopt naast de andere whens.
- `forward(3)` en `back(1)`: blok voor blok, precies van midden naar midden, één blok op of af. Staat er iets in
  de weg (een muur, een gat), dan stopt hij en is `robot.blocked` waar. Achteruit blijft hij vooruit kijken.
- `turn_left()` en `turn_right()`: een kwartslag. `robot.facing` zegt welke kant hij op kijkt ("north"...).
- `goto(x, y, z)`: naar een plek lopen. Alleen met de **Pathfinding**-module op een van zijn pinnen.
- `charge()` of `charge(80)`: hij loopt naar zijn dock, laadt (tot 80%), stapt eruit en loopt terug naar waar hij
  was. Daarna gaat zijn programma verder.
- `stop()`: hij zet zichzelf uit en loopt naar zijn dock.
- `scanPin = pin(1)` geeft pin 1 een naam (zoals in C++); `read(scanPin)` en `write(laserPin, true)` gebruiken
  de modules op zijn pinnen (zie hieronder, "Zien en schieten"). Een Scan ziet pas iets als je programma hem ergens
  leest met `read(scanPin)`: de naam alleen is niet genoeg. In de app Robots staat wat er
  op de pinnen van je robots zit; typ `scanPin = pin(1)` zelf in je code (de Browser heeft een tutorial voor een robot).
- Gegevens: `robot.battery` (0-100), `robot.x`, `robot.y`, `robot.z`, `robot.facing`, `robot.name`,
  `robot.blocked` en `robot.connected`.

**Het programma naar de robot.** In de app **Robots** heeft elke robot een knop **Program**: kies een
robotprogramma, en de kern stuurt hem een kopie. De robot bewaart die zelf (ook in zijn item als je hem
oppakt). Verander je het programma later op de server, dan zegt de app "(older than on the server)" tot je
hem opnieuw stuurt. Een robot die ver weg is, krijgt het als hij terug is.

**Verbinding.** Een robot praat alleen met zijn server als hij **verbinding** heeft: hij staat in het gebied
van je kern, hij is van jou (of van iemand die daar vertrouwd is), de kern heeft stroom en je server draait.
Dan gaan `say(...)`, `log(...)`, `alarm(...)`, `on/off/toggle/pulse("Door")` en `is_on("Door")` via de server,
en `send("corner")` laat elke `when message("corner"):` op je server beginnen; daar zijn `sender.name` en
`sender.x/y/z` de robot die het stuurde. Zonder verbinding gebeurt dat niet, maar loopt hij gewoon door.

**De server stuurt robots aan.** In een gewoon diagram: `order("Guard 1", "attack")` of met een plek erbij
`order("Guard 1", "attack", x, y, z)`, `activate("Guard 1")` en `deactivate("Guard 1")`. Een opdracht
onderbreekt wat de robot doet: zijn `when ordered("attack"):` loopt (met `order.x/y/z`), en daarna gaat hij
verder waar hij was. Heeft hij geen `when ordered` met die naam, dan negeert hij hem (dat staat in het
logboek). Een robot die ver weg is, krijgt zijn opdracht als hij terug is.

**Zintuigen zoals een bewaker** (7 november, hoofdstuk 60). Twee whens zonder haakjes: `when heard:` bij lawaai
binnen zijn bereik (met `sound.x/y/z` en `sound.kind`: "shot", "explosion", "block", "steps", "door" of "fall"; dat
hoort hij met zijn oren, daar is geen Scan voor nodig) en `when body_seen:` één keer per lichaam dat zijn Scan ziet
(met `body.x/y/z`). Ze beginnen zoals een opdracht: wat hij deed wacht even en gaat daarna verder; een echte opdracht
van de server gaat voor. Zijn meter, `robot.alert` (0-100; bij een drone `drone.alert`), loopt vol zolang zijn Scan
iemand ziet die door het filter van zijn Face Recognition komt, sneller dichtbij of rennend, trager ver weg of
sluipend; `read(scanPin)` is al meteen waar. Boven een robot staat dan hetzelfde **?** of **!** als boven een
DLA-soldaat, en op je scherm loopt het oog vol. Sinds 17 november (hoofdstuk 137) kan dat alleen nog met een **Scan
die zijn programma leest** (zie "Je Scan moet je lezen" bij "Zien en schieten"): zonder blijft zijn meter op 0, zonder
oog en zonder **?** of **!**, en begint `when body_seen:` nooit.

**`when spotted:` bestaat niet meer** (sinds 17 november). Wil je dat hij iets doet als hij iemand ziet, lees dan zelf
zijn Scan in een when; moet hij eerst zeker zijn, kijk dan ook naar zijn meter. Dit doet wat `when spotted:` deed: één
keer "contact" als zijn meter vol is, en pas opnieuw als die weer leeg was.

```
scanPin = pin(1)
reported = false

when every(1):
    if read(scanPin) and robot.alert >= 100:
        if not reported:
            reported = true
            send("contact")
    elif robot.alert == 0:
        reported = false
```

Ook `target.name` en `target.x/y/z` zijn weg: een wapen dat aan staat, schiet al op wie zijn Scan ziet, en
`read(facePin)` zegt wie het is. Een oud programma met `when spotted:` (op je server, op een robot of drone, op een
SD-kaart of in je templates) laadt gewoon: die hele when wordt commentaar (een `#` voor elke regel), met twee regels
uitleg erboven, en de rest doet wat het deed (in de blokjes is die when weg). Typ je toch `when spotted:` of
`target.x`, dan zegt Check wat je nu schrijft: `scanPin = pin(1)` bovenaan en `if read(scanPin):` in een when.

Hoe snel hij loopt en hoeveel hij per tick doet, staat in `config/imttech.toml` onder `[robots]`
(`stepsPerTick`, `maxRuns`, `walkFactor`, `stuckSeconds`, `turnSeconds`, `gotoSeconds`).

### Zien en schieten: de modules in je programma
Wat er op de pinnen van een robot gesoldeerd zit, gebruik je in zijn programma met `read(pin)` (wat zegt de
module?) en `write(pin, true)` of `write(pin, false)` (zet hem aan of uit). Geef de pin eerst een naam:
`scanPin = pin(1)`. In de app Robots staat wat er op de pinnen van je robots zit, en de Browser heeft voorbeelden voor robots.

Sensoren beginnen aan, wapens uit. Start de robot opnieuw (uit en aan, neergeschoten, een nieuw programma), dan staat
alles weer zo.

| Module | `read(pin)` | Aan | Uit (`write(pin, false)`) |
|---|---|---|---|
| **Scan** | `true` als hij een speler ziet: voor hem, links, rechts, boven of onder (nooit achter hem), tot het bereik van zijn hoofd (een drone 30 blokken), niet door muren. Leest zijn programma hem nergens, dan ziet hij niemand (zie hieronder) | zo begint hij | hij ziet niemand |
| **Distance** | hoeveel blokken tot wat recht voor hem staat (een muur vlak voor hem = 1, niets = 99) | zo begint hij | altijd 99 |
| **Face Recognition** | de naam van wie zijn Scan ziet (`""` = niemand; ook zonder Scan, of als zijn programma de Scan niet leest) | zo begint hij; met `write(facePin, "strangers")` kies je wie hij zoekt: `"everyone"`, `"strangers"`, `"trusted"`, `"trainee"` (zie Training) of een naam | hij herkent niemand, en zijn Scan telt iedereen |
| **Pathfinding** | `true` zolang hij met `goto` onderweg is | zo begint hij; zonder deze module werkt `goto` niet | een nieuwe `goto` lukt niet (`robot.blocked`) |
| **Laser** | `true` als hij kan schieten | hij schiet zodra hij klaar is (elk schot kost batterij) | zo begint hij: hij schiet niet |
| **Gun** | hoeveel kogels hij nog heeft | hij schiet zodra hij klaar is (elk schot kost één Robot Ammo) | zo begint hij: hij schiet niet |
| **Solar Panel** | hoeveel zon hij vangt (0-100); hij laadt er zelf mee, ook als hij uit staat | zo begint hij | 0, en hij laadt niet |
| **Camera** | `true` als iemand door zijn ogen kijkt | zo begint hij | geen beeld |

**Je Scan moet je lezen** (sinds 17 november, hoofdstuk 137). Een robot of drone ziet alleen iemand met een Scan die
aan staat en die zijn programma ergens **leest**: `read(scanPin)` (met `scanPin = pin(1)` bovenaan) of `read(pin(1))`,
in een when, een lus of een def. Alleen `scanPin = pin(1)` is niet genoeg, en `write(scanPin, ...)` telt niet. Een
pinnummer dat pas uitgerekend wordt (`read(p)` met `p` uit een lus), telt vanaf de eerste keer dat die read echt
gebeurt. Zonder zo'n Scan ziet hij niemand: `read(facePin)` is `""`, zijn meter blijft op 0 (geen oog op je scherm,
geen **?** of **!**), `when body_seen:` begint niet, en een wapen dat aan staat, schiet recht vooruit (zie
"Schieten"). Zijn Scan kijkt naar de hele voorkant, de kant van zijn hoofd (bij `aim(x, y, z)`: naar die plek):
recht vooruit, links, rechts, boven en onder, maar nooit achter hem. Hoe ver hangt aan zijn hoofd (Commando 30 blokken,
Trainer en Super Battle 26, Battle 22); een drone kijkt 30 blokken ver. Tot 17 november werkte een Scan ook als zijn
programma hem niet las, minder ver en met een kijkhoek per hoofd (een Trainer-hoofd en een drone keken rondom).

Een voorbeeld van een bewaker: hij zoekt vreemden, zet zijn laser aan, en schiet zodra hij er een ziet. Zie je het
alarm? Dat gaat apart, om de seconde, zolang hij iemand ziet. En die `read(scanPin)` doet nog iets: zonder die regel
zag hij niemand en schoot zijn laser recht vooruit.

```
scanPin = pin(1)
facePin = pin(2)
laserPin = pin(3)

when started:
    write(facePin, "strangers")
    write(laserPin, true)

when every(1):
    if read(scanPin):
        alarm("Intruder near " + robot.name)
```

**Wie ziet hij?** Spelers in creative of die alleen toekijken ziet hij niet (net als monsters en torentjes).
Met "strangers" ziet hij alleen wie niet bij je basis hoort, met "trusted" juist jou, je team en vertrouwde
spelers. Dat vraagt hij aan de server: **zonder verbinding** ziet hij met die twee niemand (zo schiet hij nooit
op een vriend omdat hij het niet weet). Een naam herkent hij altijd.

**Schieten.** Een wapen dat aan staat, schiet zodra het klaar is, tot je het uitzet. Hij schiet op wie zijn Scan ziet
(door het filter), de dichtste eerst; ziet die niemand, dan wacht hij. Een schot reikt 24 blokken (`shotRange`), een
Scan soms verder (tot 30): staat iedereen die hij ziet verder dan zijn wapen reikt, dan wacht hij ook. Zonder werkende
Scan (geen Scan-module, zijn Scan uit, of zijn programma leest hem nergens) schiet hij recht vooruit en raakt hij wat
daar staat (tot 24 blokken). Schiet hij zo recht vooruit met een Scan die zijn programma niet leest, dan zegt het
logboek van je kern dat (hooguit één keer per minuut): "Guard 1: its program never reads its Scan (read(scanPin)), so
it sees nobody and fires straight ahead". De laser zit aan zijn rechterarm, het geweer aan zijn linker. Hoe snel hij
opnieuw kan schieten, hangt aan zijn armen (Super Battle het snelst, Battle het traagst). Een muur en een schildkoepel houden een schot tegen; spelers raakt hij alleen
als PvP aan staat (of als het de trainee van een training is). **Robot Ammo** maak je van buskruit, een koperstaaf en twee ijzerklompjes (16 kogels);
rechtsklik je robot ermee om hem te laden (tot 64), en zijn scherm zegt hoeveel hij er nog heeft.

**Richten op wat jij kiest.** `aim(x, y, z)` richt zijn wapens op die plek: zijn hoofd draait erheen (en zijn lijf, als
hij stilstaat), en een wapen dat aan staat, schiet die kant op en raakt wat op die lijn staat, ook een muur of iets
waar hij niet op richtte. `aim()` richt hem weer op wie zijn Scan ziet (leest zijn programma zijn Scan niet, dan op
niemand: dan schiet hij weer recht vooruit). Vooruit blijft vooruit: `forward(3)` loopt gewoon
de kant op die hij al op liep. Zo schiet hij op de plek uit een opdracht:

```
laserPin = pin(3)

when ordered("fire"):
    aim(order.x, order.y, order.z)
    write(laserPin, true)
    wait(5)
    write(laserPin, false)
    aim()
```

**Door zijn ogen kijken.** Een robot met een Camera-module en verbinding staat in de app **Cameras** tussen je
camera's, met ROBOT erbij. Het beeld loopt met hem mee; draaien doet zijn programma.

**De Ion Blaster.** Een wapen voor jou (lapis, twee ijzer, een Computer Chip en redstone). Rechtsklik: een blauwe
straal die een robot laat neervallen. Hij ligt dan op zijn rug, zijn programma staat stil en zijn camera geeft
geen beeld, maar kapot is hij niet: na 60 seconden staat hij weer op en begint zijn programma opnieuw. Op
spelers en dieren doet de straal niets. Wil je een robot echt kapot, gebruik dan een gewoon wapen.

De getallen staan in `config/imttech.toml` onder `[robots]` (`laserDamage`, `laserEnergy`, `gunDamage`,
`shotRange`, `maxAmmo`, `solarCharge`, `ionDownSeconds`, `ionRange`, `ionCooldown`, en per stijl
`armsFireInterval` en `headScanReach`). `headScanReach` is hoe ver zijn Scan kijkt: 30, 26, 22 en 26 blokken voor
Commando, Trainer, Battle en Super Battle (tot 17 november `headScanRange` met 14, 12, 10 en 12, en `headScanAngle`
voor hoe breed). Een nieuwe naam, zodat ook een bestaand configbestand de nieuwe getallen krijgt; had je het oude getal
zelf veranderd, zet het dan opnieuw. Hoe breed staat niet meer in de config: elke Scan kijkt naar de voorkant.

### Security drones: een vliegende robot
Een **Security Drone** is een guard robot die vliegt: dezelfde printplaat met 8 pinnen, dezelfde modules en
hetzelfde solderen, een batterij, aan en uit, de Ion Blaster, en een programma uit de app Logic. Je **bouwt** hem
aan de werkbank: ijzer, een amethist, redstone, een **Robot Circuit Board** en een **Computer Chip**.

**Zijn dock.** Zet hem met een rechtsklik op een **Drone Dock**: dat is zijn thuis en zijn lader (hangt het dock aan
het stroomnet, dan laadt hij daar). Op een ander blok hangt hij erboven, zonder thuis. Hij heet "Drone 1",
"Drone 2"... Je mag hem alleen op je eigen dock zetten, of op een dock in een basis waar je vertrouwd bent.
Rechtsklik op een dock zegt hoe het met zijn drone gaat ("Drone 1 is charging (56%)"). Sneak + rechtsklik op de
drone met een lege hand: hetzelfde scherm als een robot (Switch on/off, Rename, **Board** om te solderen, Pick
up). De modules zie je op de drone: een radarkoepel (Scan), een cyaan lensstrook (Face Recognition), een rood
sensoroogje (Distance), een antenne (Pathfinding), een laserloop en een geweerloop onder zijn buik, twee
zonnevleugels en een camera onder zijn neus.

**Aan en uit.** Aan op zijn dock: hij stijgt een blok op, en dan begint zijn programma. Uit: hij vliegt terug naar
zijn dock en landt erop. Is zijn batterij leeg, of raakt de Ion Blaster hem, dan valt hij naar de grond (zonder
schade).

**Repareren.** Net als een robot: hij herstelt nooit vanzelf (ook niet op zijn dock), en oppakken onthoudt zijn
schade. **Rechtsklik met ijzer**: 4 leven per staaf (hij heeft er 16), zie "Repareren" bij de guard robots.

**Zijn rotors.** Zolang zijn rotors draaien, hoor je ze: een heel zacht "brrr" dat opspint als hij opstijgt, iets
hoger klinkt als hij vliegt of stijgt, en wegzakt als hij landt of valt. Op zijn dock laden doet hij met stilstaande
rotors. Hoe hard: de balk **I.M.T Technology** in Opties > Muziek & geluid.

**Zijn programma.** In de app Logic druk je op **+** en kies je **Drone program** (een lichtblauwe **D** in de
lijst). Het kent alles van een robotprogramma (zie "Robots programmeren" en "Zien en schieten"), maar met
`drone.` in plaats van `robot.`, en hij kan omhoog en omlaag:

```
scanPin = pin(1)
laserPin = pin(3)

when started:
    up(2)
    while true:
        if drone.battery < 30:
            charge(50)
        forward(3)
        turn_right()
        if read(scanPin):
            send("intruder")
```

- `up(2)` en `down(1)`: blok voor blok recht omhoog of omlaag. Niet door een plafond en niet door de grond: dan
  stopt hij en is `drone.blocked` waar.
- `forward(3)` en `back(1)`: op dezelfde hoogte, blok voor blok. `goto(x, y, z)` (met de Pathfinding-module)
  vliegt om muren heen. `charge()` vliegt naar zijn dock, landt, laadt, stijgt op en vliegt terug naar waar hij
  was.
- Gegevens: `drone.battery`, `drone.x`, `drone.y`, `drone.z`, `drone.height` (hoeveel blokken lucht er onder hem
  zijn), `drone.facing`, `drone.name`, `drone.blocked` en `drone.connected`.
- Zijn Scan kijkt 30 blokken ver, naar voren, opzij, omhoog en omlaag, maar nooit achter hem (tot 17 november
  rondom, 16 blokken), en alleen als zijn programma hem leest (zie "Je Scan moet je lezen"). Zijn camera in de app
  **Cameras** (met DRONE erbij) kijkt een beetje naar beneden.

In de app **Robots** staat "drone" in de kolom TYPE, en **Program** toont je droneprogramma's. Je server stuurt hem
aan zoals een robot: `order("Drone 1", "attack", x, y, z)`, `activate("Drone 1")`, `deactivate("Drone 1")`.

**De schakelaar Drones.** De kern maakt geen gratis drones meer. De schakelaar **Drones** in de apps Access en
Devices zet al je security drones in zijn gebied aan of uit (uit: ze vliegen naar hun dock en landen). In de app
**Devices** staan ze bij DRONES, met hun batterij. Oude drones uit een bestaande wereld ("Patrol drone 1")
blijven werken tot ze neergeschoten worden.

**DLA's drones.** In de hangar van een DLA Tower staan zes Drone Docks; op vier zette DLA een security drone
("Tower drone 1" tot 4) met Scan, Face Recognition, Laser en Pathfinding, en zijn programma **Tower patrol**: ze
vliegen rondjes door de hangar en schieten op iedereen die ze zien (voor een drone van niemand is iedereen een
vreemde, en het is de toren die schiet, dus ook zonder PvP). Sinds 17 november leest dat programma zijn Scan
(`read(scanPin)`): ziet een drone iemand, dan blijft hij hangen, en is zijn meter vol, dan meldt hij één keer
"contact" (opnieuw pas als zijn meter weer leeg was). Bij lawaai komt hij kijken (als hij niemand ziet). Gaat het
alarm (iemand begint de kern te hacken), dan komen ze naar de indringer. **Hack je de toren, dan zijn ze van jou.** Let
op: om te weten wie er vreemd is, hebben ze dan verbinding nodig (een eigen server in het gebied van de kern); zonder
verbinding schieten ze op niemand. Een drone die nog Biebia's oude programma draait (uit een oude wereld, ook als je
hem al hackte), krijgt het nieuwe vanzelf als hij geladen of weer neergezet wordt; een programma dat je er zelf op
zette, blijft staan.

De getallen staan in `config/imttech.toml` onder `[robots]` (`droneHealth`, `droneBattery`,
`droneDockChargeRate`, `droneDrainOn`, `droneDrainFlying`, `droneSpeed`, `droneScanReach`,
`droneFireInterval`, `droneTakeOff`) en `[security]` (`towerDrones`). `droneScanReach` (30) heette tot 17 november
`droneScanRange` (16), met `droneScanAngle` (360) erbij: een nieuwe naam, zodat ook een bestaand configbestand de 30
krijgt.

### De RC Car: een autootje dat je programmeert (sinds 14 november)
Een **RC Car** is een klein geel autootje met een boor vooraan en een laadbak achterop. Het doet niets uit zichzelf, en
een nieuwe auto heeft **geen programma**: **jij schrijft het**, en dan mijnt en bouwt het voor je, zoals de Agent in
Minecraft Education. Sinds versie 2.18 schrijf je het op de **server** van je basis, als **RC program** in de app Logic,
en laad je er een kopie van op de auto (zie "Zijn programma" hieronder). De server heb je alleen nodig om te laden:
daarna draait de auto zijn kopie zelf, ook ver van je basis.

**Maken.** Aan de werkbank: een **Iron Drill Head**, een **Computer Chip** en een kist bovenaan; ijzer, een **Robot
Circuit Board** en ijzer in het midden; plastic, redstone en plastic onderaan. De **RC Controller**: een
bliksemafleider linksboven; een stenen knop, een Computer Chip en een stenen knop in het midden; plastic, redstone en
plastic onderaan. De boorkop staat hieronder. Alles staat op het tabblad **Robots**.

**Neerzetten en oppakken.** Rechtsklik met de auto op een blok: hij staat daar, met zijn neus de kant op waar jij
kijkt (dat is "vooruit"), en hij is van jou. Oppakken: **Pick up** op zijn scherm, of **sneak + slaan**. Zijn naam,
programma, energiecel, boorkop, arm en kofferbak zitten in het item, dus zet je hem ergens anders neer, dan is het
dezelfde auto.

**Stroom.** Hij rijdt op een **Energy Cell** (dezelfde als van de lasergeweren; je laadt hem in het **Charging
Station**). **Rechtsklik op de auto met een cel**: die gaat erin, en de cel die erin zat krijg je terug. Rijden kost 10
FE per blok, breken 30 FE per punt hardheid (steen 45, aarde 15), plaatsen 10: een volle cel is ruim 350 blokken steen.
Is de cel leeg midden in een klus, dan **wacht** hij en lees je dat in de chat (op zijn scherm staat WAITS FOR POWER); zijn
lichtjes zijn dan uit. Wissel de cel (of haal hem eruit met **Cell out** en zet er een volle in) en hij gaat verder waar
hij was: `forward(5)` waarvan hij er twee reed, rijdt nog drie, en het programma loopt door met al zijn namen en lussen
(hoofdstuk 139; eerst begon je programma weer bij het begin). Ook op een RC-Charger gaat hij vanzelf verder. Met **Stop**
gooi je de klus weg. Een stap met de pijltjes wacht niet, en laadt de wereld opnieuw, dan is de klus weg (zoals elke klus
die liep).

**De boorkop.** Hoe snel hij boort, hangt af van zijn boorkop. Er zijn er vier:

| Boorkop | Snelheid | Een blok steen | Breekt ook obsidiaan |
|---|---|---|---|
| **Iron Drill Head** (zit op een nieuwe auto) | 25% | 1,5 seconde | nee |
| **Steel Drill Head** | 40% | 1 seconde | nee |
| **Titanium Drill Head** | 65% | 0,6 seconde | ja |
| **Netherite Drill Head** | 100% | 0,4 seconde | ja |

Netherite is zo snel als jij met een ijzeren pickaxe. Een kop van ijzer, steel of titanium maak je van 4 staven (één
boven, drie in het midden) met redstone eronder; de netherite kop van een **Titanium Drill Head** met 2 staven
netherite. **Rechtsklik op de auto met een boorkop**: die zit erop, en de kop die erop zat krijg je terug. De boor van
de auto krijgt de kleur van zijn kop, en zijn scherm zegt welke hij heeft. **Bedrock** breekt geen enkele kop. Probeert
hij iets wat zijn kop niet aankan, dan is `car.blocked` waar en staat op zijn scherm welke kop hij nodig heeft.

**De RC Robot Arm** (sinds versie 2.16). Een nieuwe auto heeft alleen de boor op zijn neus: hij breekt enkel het blok
**recht voor zich**, en hij komt alleen bij de kist recht voor zich. Om **boven of onder zich** te minen (`mine_up()`,
`mine_down()`), zijn boor hoger te zetten (`arm_up()`) of een kist hoger te bereiken, heeft hij een **RC Robot Arm**
nodig. Maken: bovenaan een ijzer in het midden en een zuiger rechts; een ijzer in het midden; plastic, een Computer
Chip en plastic onderaan (de voet). Gespiegeld mag ook.
**Rechtsklik op de auto met de arm**: hij zit erop, en zijn boor zit voortaan op die arm (met dezelfde boorkop). Je ziet
het aan de gele behuizing achter zijn boor. Eraf halen: **Arm off** op zijn scherm (van dichtbij); je krijgt de arm terug.
Zonder arm geven `mine_up()`, `mine_down()`, `arm_up()` en `arm_down()` `car.blocked`, en op zijn scherm staat waarom.
Een auto die vóór deze versie al ergens stond, of die je had opgepakt, heeft zijn arm gehouden. Een auto die nog nooit
neergezet was (nieuw van de werkbank), heeft er geen, net als een auto uit `/summon`.

**De kofferbak.** **Rechtsklik op de auto**: zijn kofferbak gaat open (18 vakjes; dat mag iedereen, zoals bij een
kist). Wat hij breekt gaat erin; is hij vol, dan blijft het op de grond liggen. Wat hij plaatst komt eruit. Een RC Car,
een shulkerdoos en een volle Ammo Box of pouch passen er niet in, en de auto zelf past niet in een rugzak of
shulkerdoos (geen dozen in dozen).

**Zijn scherm.** **Sneak + rechtsklik** op de auto met een lege hand (alleen jij; een ander alleen in een basis waar
jullie allebei bij horen). Bovenaan wat hij doet (READY, RUNNING strip_mine, NO CELL...), zijn batterij, zijn kofferbak en zijn
boorkop, en de regel **Arm**: heeft hij een RC Robot Arm, dan hoe hoog die staat (height 0 of 5), twee knopjes om hem
een blok hoger of lager te zetten, en **Arm off**.
Links zijn **functies**: klik er een aan en hij voert haar uit **vanaf de plek waar hij staat**. Rechts rijd
je hem met de hand, één stap per klik (Forward, Back, Left, Right, Mine, Up, Down): zo zet je hem goed voor je een
functie start. Boven de functies staat welk RC program erop staat. Onderaan: **Start** (zijn hoofdprogramma),
**Stop**, **Program** (de RC programs van je server, zie hieronder), **Cell out**, **Pick up**, en zijn naam. Rijdt hij van je weg terwijl het scherm open staat, dan blijven de knoppen werken tot 64 blokken ver;
alleen oppakken, de cel eruit halen en de arm eraf halen moet van dichtbij (8 blokken). Zonder arm staan Up en Down
(boven en onder hem boren) uit.

**Zijn programma** (sinds versie 2.18 op je server). Je schrijft het in de app **Logic** op de desktop van je Security
Core: **+** en dan **RC program** (in de lijst met een groene **C**). Het is de editor die je kent: kleuren,
**Ctrl+Spatie** toont wat je kunt typen, **Check** kijkt het na, **Save** bewaart het op de server, en de app **IMT BrowsingPower**
heeft tutorials voor de auto (Ctrl+Spatie in de editor toont alles wat de auto kent). Een RC program neemt evenveel plaats in als
een serverdiagram of een robot- of droneprogramma: dezelfde ruimte op de SSD. Een maximum van 16 per server is er
sinds 27 november niet meer: je maakt er zoveel als je opslag toelaat (alleen een veiligheidsgrens van 1000, `[logic]
maxPrograms` in `imttech.toml`, en die haal je niet). Het is
hooguit 8000 tekens lang (zoveel kan een auto bewaren). De server voert het zelf niet uit; het is voor je auto's.

Op de auto laden kan op twee plekken:
- Op **zijn scherm**: **Program** toont de RC programs van de server van de basis waar hij staat. Klik er een aan
  (rechts zie je de code) en druk op **Load onto car**; onderaan staat of het lukte. Daarvoor moet de auto in het
  gebied van die basis staan, moet
  zijn eigenaar daar bij horen (de eigenaar van de kern, iemand die in die basis vertrouwd is, of zijn team als dat in de
  config aan staat), moet jij daar vertrouwd zijn, en moet de server draaien. Lukt het niet, dan staat er waarom.
- In de app **Robots** op de desktop: je auto's staan daar onder je robots en drones (soort **car**; alleen auto's die
  nu geladen zijn), met wat ze doen, hun batterij en hun RC program. Kies een auto en druk op **Program** (met dezelfde
  regels als op de auto: ook hier moet je de auto mogen besturen en moet de server draaien).

De auto krijgt een **kopie**: verander je het programma later op de server, dan houdt hij zijn versie tot je het
opnieuw laadt (de app Robots zegt dan "older than on the server"; staat hij in een andere basis, dan zegt hij dat zijn
programma van de server van een andere basis komt). Die kopie gaat mee als je hem oppakt. Een auto die je vóór deze
versie op de auto zelf programmeerde, houdt dat programma (in de app Robots: "(its own)") tot je er een RC program op
laadt. **Program** op de auto toont die oude code bovenaan in de lijst ("(its own code)"): klik in de code, Ctrl+A en
Ctrl+C, en plak hem in een nieuw RC program in de app Logic. Een nieuwe auto heeft geen programma: je schrijft alles zelf. Twee voorbeelden om over te typen (ze
staan ook in How it works, **W** op de auto):

```
def strip_mine():
    for i in range(20):
        mine()
        forward(1)
        mine_up()
```

Dat is een gang van 2 hoog en 20 lang: breek voor je, stap naar voor, breek boven je (dat laatste kan alleen met een
RC Robot Arm; zonder arm wordt het een gang van 1 hoog, waar de auto net in past). En een kamer van 5 breed, 3 hoog
en 5 diep. Zet de auto vóór de kamer (waar de deur komt): de kamer komt voor hem en rechts van hem, en hij eindigt weer
waar hij begon. De functie `dig` breekt drie blokken hoog met zijn **arm** (zie hieronder):

```
def dig():
    mine()
    arm_up()
    mine()
    arm_up()
    mine()
    arm_down(2)

def room():
    dig()
    forward(1)
    for row in range(5):
        for step in range(4):
            dig()
            forward(1)
        back(4)
        if row < 4:
            turn_right()
            dig()
            forward(1)
            turn_left()
    turn_left()
    forward(4)
    turn_right()
    back(1)
```

Een **hogere kamer of gang** (sinds hoofdstuk 121): de arm komt tot vijf blokken hoog, dus de auto breekt tot zes
blokken boven elkaar zonder te bewegen. Voor 5 hoog schrijf je `dig` zo: vier keer breken en de arm een blok hoger, dan
het bovenste blok, en de arm in één keer weer omlaag. Met `range(5)` en `arm_down(5)` wordt het 6 hoog.

```
def dig():
    for i in range(4):
        mine()
        arm_up()
    mine()
    arm_down(4)
```

- **Elke `def naam():`** (zonder iets tussen de haakjes) is een **functie**: een knop op zijn scherm en op de RC
  Controller. Een def met parameters (`def lane(int length):`) is een hulpje dat je andere stukken gebruiken.
  **`when started:`** is het hoofdprogramma: dat loopt als je op Start drukt.
- **Rijden**: `forward(3)`, `back(1)` (hij blijft dezelfde kant op kijken), `turn_left()`, `turn_right()`. Hij rijdt
  één blok op of af. Een muur, of een gat van meer dan één blok: hij stopt, en `car.blocked` is waar.
- **Breken**: `mine()` (het blok voor hem), `mine_up()` (boven hem), `mine_down()` (onder hem: hij zakt in het gat).
  Boven en onder hem alleen met een **RC Robot Arm**.
  Het heet `mine` omdat `break` al het woord is om uit een lus te stappen. Valt er **grind of zand** in het gat, dan
  wacht hij tot het ligt en breekt hij dat ook: na `mine()` is de plek echt vrij.
- **De arm** (sinds versie 2.15; sinds versie 2.16 alleen met een **RC Robot Arm**): de boor zit op een arm die je
  programmeert. `arm_up()` zet hem een blok hoger,
  `arm_down()` een blok lager; met een getal meer tegelijk (`arm_up(5)`, `arm_down(2)`). Hij komt **vijf blokken**
  boven het blok voor de auto (sinds hoofdstuk 121; daarvoor twee), dus zes blokken hoog. Alles wat de auto **voor
  zich** doet, doet hij op de hoogte van zijn arm: `mine()`, `place()`, `block()`, `unload()` en de kisten hieronder.
  Je ziet de arm langs een mast omhoog schuiven (een stuk mast per blok).
  `car.arm` zegt hoe hoog hij staat (0 tot 5); wil je hoger dan 5 of lager dan 0, dan is `car.blocked` waar. De arm
  een blok bewegen kost 5 FE. **`mine(2)`, `mine_up(2)` en `mine_down(2)` bestaan niet meer** (jouw keuze: de arm is
  er nu voor alles wat verder dan één blok reikt): schrijf `arm_up()` en dan `mine()`. Naar beneden kan de arm niet:
  herhaal daar `mine_down()` (na elke keer zakt de auto in het gat). De editor zegt het als je het oude nog typt. Een
  auto die het oude nog in zijn programma heeft, doet niets tot je die regel aanpast: op zijn scherm staat welke.
  De nieuwe woorden (`arm_up`, `arm_down`, `take`, `put`, `check`) mag je ook als eigen naam gebruiken, zoals vóór deze
  versie: heeft je programma een eigen `def check():`, dan roept `check()` die aan.
- **Kisten** (sinds versie 2.15; samen met de Storage Interface hieronder is dat je opslagsysteem): de kist, de ton, de
  trechter of de shulkerdoos **voor zijn arm**. Zonder RC Robot Arm is dat de kist recht voor hem, op zijn eigen hoogte.
  - `take("iron_ingot", 8)` neemt er 8 uit in zijn kofferbak; `take("iron_ingot")` alles van die soort; `take()` alles.
  - `put("iron_ingot", 8)` legt er 8 uit zijn kofferbak in; `put("iron_ingot")` alles van die soort; `put()` alles.
  - `if item("iron_ingot") in chest():` kijkt of het erin ligt (zo vroeg je het). `in trunk()` kijkt in zijn eigen
    kofferbak. `chest.count("iron_ingot")` en `trunk.count("iron_ingot")` tellen.
  - `chest.slots`, `chest.free` (lege vakjes) en `chest.items` (hoeveel voorwerpen): `chest.slots` is 0 als daar geen
    kist staat. Bij een Storage Interface gaan `chest.slots` en `chest.free` over de PICK-UP-vakjes (daar legt `put()`
    in) en `chest.items` over de vakjes om op te bergen (daar neemt `take()` uit).
  - `check()` kijkt alleen: zijn Storage Interface onthoudt dan wat erin zit. Dat gebeurt ook bij elk ander woord
    hierboven.
  - De naam is die van Minecraft (`"iron_ingot"`; met F3+H zie je hem onder elk voorwerp), hoofdletters en spaties mogen
    (`"Iron Ingot"`), en van een mod met zijn voorvoegsel (`"imttech:polymer"`). Een naam die leeg is (bijvoorbeeld
    `order.item` buiten een bestelling) is niets, niet "alles": `take(order.item)` doet dan niets. Lukt het niet (geen
    kist, niets van die soort, de kist of de kofferbak vol), dan is `car.blocked` waar en staat op zijn scherm waarom.
    Nemen of leggen kost 5 FE. Wat niet in zijn kofferbak past (een shulkerdoos, een volle Ammo Box of pouch) neemt hij
    niet, en `in chest()` en `chest.count(...)` tellen het niet mee.
  - Net als jij te voet opent hij geen kist buiten de wereldrand of in de spawnbescherming van een server, en bij een
    dubbele kist tellen allebei de helften (een slot of een zone op de ene helft geldt ook voor de andere).
- **Plaatsen**: `place()` (voor hem), `place_up()` (boven hem), `place_down()` (onder hem: hij komt zelf een blok
  hoger te staan, zoals jij een pilaar bouwt). Hij neemt het eerste blok uit zijn kofferbak, of het soort dat je
  zegt: `place("cobblestone")`. Alleen gewone blokken van één blok, op een vrije plek: geen kist, oven, bed,
  machine, deur of hoge plant, en geen halve plaat op een halve plaat.
- **Kofferbak**: `collect()` raapt op wat er rond hem ligt; `unload()` legt alles in de kist voor hem (staat daar geen
  kist: op de grond).
- **Kijken**: `block()`, `block_up()` en `block_down()` zeggen welk blok er zit: `"stone"`, `"diamond_ore"`,
  `"air"`, `"water"`. Bijvoorbeeld `if block() == "diamond_ore":`.
- **Wat hij weet**: `car.battery` (0 tot 100), `car.blocked`, `car.full` (de kofferbak is vol), `car.items`,
  `car.blocks` (hoeveel blokken hij nog kan plaatsen), `car.arm`, `car.x`, `car.y`, `car.z`, `car.facing`, `car.name`.
- **Verder**: `say("...")` (hij zegt het in je chat), `wait(2)`, `stop()` (zijn programma stopt hier), en alles van de
  taal: `for i in range(3):`, `while ...:`, `if ...:` met `else:`, `break`, en namen (`count = 0`).

**De RC Controller.** **Rechtsklik op een auto** met de controller in je hand: gekoppeld. (Zet je een auto neer terwijl
je een controller bij je hebt die nog nergens mee gekoppeld is, dan koppelt die vanzelf.) Daarna opent **rechtsklik**
(in de lucht of op een blok) het scherm van die auto, tot 64 blokken ver: een functie kiezen, Start, Stop, de pijltjes
en een RC program laden (als hij in je basis staat). Alleen oppakken, de cel eruit halen en de arm eraf halen kan niet van ver. Te ver, of de auto is opgepakt: "No signal".
De koppeling blijft als je de auto oppakt en ergens anders neerzet.

**Goed om te weten.**
- Hij doet **één klus tegelijk**: is hij bezig, druk dan eerst op Stop.
- Hij breekt en plaatst met de rechten van **wie de klus startte**. In een **beschermde zone** dus alleen als die
  speler daar mag bouwen (en uit zo'n zone raapt hij ook niets op, en hij opent er geen kisten: hij neemt er niets
  uit, legt er niets in en ziet niet wat erin zit); de spawnbescherming van een server geldt ook voor
  hem. Een kist met een slot erop opent hij nooit. Een gebarsten blok blijft gebarsten, slopen in een DLA Tower telt voor wie de klus startte, en
  bewakers horen hem boren.
- **Andermans auto** bestuur je alleen in een basis waar jullie allebei bij horen. Staat hij in jouw beschermde zone,
  dan mag je hem stilzetten en oppakken (**sneak + slaan**): laat je auto dus niet achter in de zone van een ander.
- Hij kan **niet kapot**, hij duwt niemand weg, en stromend water duwt hem niet weg. Een **EMP-granaat** stopt zijn
  klus en legt hem even stil. Een naamkaartje werkt alleen op je eigen auto.
- Hij werkt zolang het stuk wereld waar hij staat geladen is: loop je honderden blokken weg, dan staat hij stil tot je
  terug bent (en begint hij niet vanzelf opnieuw).
- De getallen staan in `config/imttech.toml` onder `[rcCar]`: `speed`, `mineSpeed`, de snelheid van elke boorkop
  (`drillSpeedIron`, `drillSpeedSteel`, `drillSpeedTitanium`, `drillSpeedNetherite`), `moveCost`, `mineCost`,
  `placeCost`, `controlRange`, `collectRange`, en `mayChangeBlocks` (zet dat op `false` op een server waar spelers zelf
  moeten mijnen: de auto's rijden dan alleen nog). Sinds versie 2.15 ook `armCost`, `chestCost`, `padRate` (de Charging
  Pad) en `mayUseChests` (zet dat op `false` en geen auto opent nog een kist).

### Drie soorten RC Car en programma's op de auto zelf (sinds versie 2.34)
Er zijn nu **drie soorten RC Car**, alle drie op het tabblad **Robots**:
- De **RC Car** (mining) is de auto van hierboven: boor en arm.
- De **Storage RC Car** werkt voor het opslagsysteem (hieronder). Recept: zoals de RC Car, met een **RC Robot Arm** in
  plaats van de boorkop. Hij komt met zijn arm.
- De **Farming RC Car** oogst gewassen. Recept: zoals de RC Car, met een **ijzeren schoffel** in plaats van de boorkop. Hij
  komt ook met zijn arm.

De soort gaat mee in het item: oppakken en weer neerzetten verandert hem niet. Een auto van voor versie 2.34 is een
mining auto.

**Oogsten met `harvest()`.** Alleen een farming auto kent `harvest()`: hij oogst het gewas vóór hem, op de hoogte van zijn
arm, en **alles**, ook een jong gewas. Wil je alleen het volgroeide, vraag dan eerst `if car.crop_ready:` (waar als het
gewas vóór de auto volgroeid is). Wat kan: tarwe, wortels, aardappels, bieten, nether wart en cacao (die zaaien zich meteen
opnieuw), zoete bessen (de struik blijft), suikerriet, cactus, bamboe en kelp (hun onderste blok blijft staan, zodat ze
terug groeien; met `arm_up()` snijd je hoger) en meloenen en pompoenen. Een oogst kost `harvestCost` energie (`[rcCar]` in
`imttech.toml`). Wat hij oogst, gaat in zijn kofferbak.

**Een programma op de auto zelf.** Op het scherm van de auto staat naast **Program** een knop **Code**: een editor voor het
programma van de auto zelf, zonder Security Core of server. **Check** zoekt fouten, **Save on car** zet de code op de auto
(de server controleert hem nog eens; een fout laat de oude code staan). Was het programma een kopie van een RC program van
je server, dan is het daarna eigen code. Een programma op slot (van een SD-kaart) kun je niet lezen of veranderen. Programma's
van de server laden met **Program** kan nog steeds.

### Het opslagsysteem: de Storage Interface, Chest Sensors en de RC-Charger (sinds 14 november)
Je bestelt een voorwerp op een scherm, en een **RC Car** haalt het uit je kistenkamer: met het programma dat **jij**
schreef. Elke stap en elke kist staat in je code. Dat is moeilijker dan een kant-en-klaar systeem, maar wie goed
programmeert, bouwt er iets echt slims mee. Het kan ook andersom: spullen inleveren, en de auto bergt ze op.

**Wat je nodig hebt.**
- Een **Storage Interface**: ijzer, een glazen ruit en ijzer bovenaan; een Computer Chip, een kist en een Computer Chip in
  het midden; ijzer, een netwerkkabel en ijzer onderaan. Hij heeft geen stroom nodig, onthoudt wie hem neerzette en
  neemt de naam van het item over (een aambeeld).
- Een **RC Car** met een RC program van je server (zie hierboven) en een **RC Robot Arm** (zonder arm komt hij alleen
  bij de kist recht voor hem, op zijn eigen hoogte), die je aan de interface koppelt.
- **Chest Sensors** als je wilt (vier per keer: redstone, een glazen ruit en redstone, met een netwerkkabel eronder).
- Een **RC-Charger** (tot hoofdstuk 140 heette hij Charging Pad) als je wilt: ijzer, een zware drukplaat (de ijzeren) en ijzer, met eronder een Power Cable, een blok
  redstone en een Power Cable.

Alles staat op het tabblad **Robots**.

**Wat de interface weet.** Hij toont alleen wat hij **weet**, op twee manieren:
1. **Een Chest Sensor ziet het live.** Rechtsklik met de sensor op een kist, ton, trechter of shulkerdoos (op elke
   kant; je hoeft niet te sneaken): hij zit erop. De sensor heeft **geen stroom** nodig, maar moet in hetzelfde
   **netwerk** zitten als de interface: met een **netwerkkabel**, of draadloos aan een **Router** (zet je hem neer bij
   een router van jou met een vrije plek, dan verbindt hij vanzelf). Een router heeft tien plekken: verbind een rij
   sensors onderling met een netwerkkabel en de hele rij kost maar één plek. Rechtsklik op een sensor en hij zegt wat
   hij ziet en welke interface dat leest. Haal je de kist weg, dan valt de sensor eraf. Een interface leest alleen
   sensors van zijn eigenaar, of uit een basis waar die eigenaar vertrouwd is: trekt een ander een kabel tot aan jouw
   netwerk, dan ziet hij je kisten niet.
2. **Een auto keek erin.** Elke keer dat een gekoppelde auto in een kist kijkt (`check()`, `take`, `put`, `in chest()`,
   `chest.count(...)`), onthoudt de interface wat erin zit: tot hij er weer in kijkt. Hij onthoudt zo 128 kisten.

Zit er een sensor op een kist, dan telt alleen de sensor. Een dubbele kist telt één keer. Een nieuwe interface weet nog
niets: laat je auto eerst een rondje `check()` doen, of plak sensors.

**Het scherm** (rechtsklik; alleen wie de interface neerzette of wie vertrouwd is in die basis, want het toont alles wat
er in je kisten ligt). Drie tabbladen rechtsboven:
- **Order**: links wat er in je opslag zit, met een zoekvak. Klik een voorwerp aan: rechts staat hoeveel er ligt en in
  hoeveel kisten. Kies het aantal met **−** en **+** (met shift: 16 tegelijk; het muiswiel werkt ook) en druk op
  **Order**. In één keer bestel je hooguit wat er in de negen afhaalvakjes past (negen stapels).
- **Store**: negen vakjes om spullen in te leggen (shift-klik werkt hier ook), en de knop **Store**. Elke soort wordt
  één bestelling.
- **Cars**: de auto's van jou binnen 32 blokken, elk met **Link** of **Unlink**. Waar de auto staat als je op Link
  drukt, is zijn **thuisplek**: daar begint hij elke bestelling (zie hieronder). Het bolletje is grijs als hij nog niet
  gekoppeld is, groen als hij klaar staat, blauw als hij bezig is en oranje als er iets is (zijn cel is bijna leeg, hij
  staat niet thuis, hij is weg). De letters **F** en **S** branden als zijn programma `when ordered("fetch"):` en
  `when ordered("store"):` heeft. Hooguit acht auto's per interface, en een auto werkt voor één interface.

Op elk tabblad staan onderaan de **PICK-UP**-vakjes (wat een auto bracht: daar pak je het) en je inventaris, en rechts
de lijst **ORDERS**: `waiting`, hoe ver hij is (`3/12`), `done`, of in oranje of rood als het niet (helemaal) lukte.
Houd je muis op een bestelling en je leest welke auto ermee bezig is en waarom hij wacht of wat er misging. Het kruisje
haalt een bestelling weg die wacht of klaar is; een lopende stop je op de auto zelf. Wie bestelde, leest ook boven zijn
werkbalk hoe het afliep.

**Het programma van de auto.** De interface start het stuk `when ordered("fetch"):` (halen) of `when ordered("store"):`
(opbergen) van een vrije gekoppelde auto die **thuis** staat: op zijn thuisplek, met zijn neus dezelfde kant op als toen
je hem koppelde, en met zijn arm beneden. Je programma is voor die plek geschreven; staat hij ergens anders (hij reed weg
met een functie, of de wereld werd bewaard terwijl hij onderweg was), dan wacht de bestelling, en zegt ze waarom. Rijd hem
dan terug (de pijltjes op zijn scherm), of koppel hem opnieuw waar hij nu staat. Zijn cel moet minstens 2% vol zijn
(anders valt hij halverwege stil), en wie bestelde moet hem mogen besturen: een auto die intussen van een ander is (of
van iemand die niet meer bij je basis hoort), krijgt geen bestellingen meer. In dat stuk weet de auto:
- `order.item` (wat, als tekst: `"iron_ingot"`), `order.count` (hoeveel) en `order.left`: hoeveel hij er nog moet
  vinden (halen) of nog moet opbergen.
- `order.known`: weet de interface een kist waar dit ligt? Dan zijn `order.x`, `order.y` en `order.z` de plek van de
  dichtstbijzijnde. Je mag ze gebruiken, maar het hoeft niet: je kunt ook gewoon elke kist langsgaan.
- De **interface zelf is voor de auto een kist**: staat hij ervoor, dan legt `put()` zijn kofferbak in de
  PICK-UP-vakjes (bij "fetch" telt dat voor de bestelling), en neemt `take(order.item, order.count)` uit de vakjes van
  Store. Bij "store" telt wat hij daarna in een kist legt.

Loopt het programma af, dan is de bestelling `done` als alles gebracht of opgeborgen is, en anders staat erbij hoeveel
wel. De auto werkt **namens wie bestelde** (in een beschermde zone opent hij alleen kisten als die speler daar mag
bouwen). Elke auto doet één bestelling tegelijk; met meer auto's lopen er meer tegelijk. Stopt een auto halverwege
(de knop Stop, een EMP), dan eindigt de bestelling daar: in de lijst staat hoeveel hij bracht en waarom hij
stopte, en wat hij al bij zich had ligt nog in zijn kofferbak. Is zijn cel leeg, dan wacht de bestelling (in de lijst
staat "its RC Car waits: its Energy Cell is empty") en gaat hij verder zodra de auto weer stroom heeft. Maak je hem los (Unlink), of verdwijnt hij (hij rijdt een
stuk wereld in dat niet geladen is), dan wacht de bestelling op een volgende auto die thuis staat, en wat al gebracht was
telt nog.

**Een voorbeeld om over te typen** (het staat ook in How it works, **W** op de interface). Schrijf het als RC program in
de app Logic en laad het op de auto. De auto staat **thuis** met zijn neus naar de interface. Rechts van hem loopt een
gang, met links van die gang vier stapels kisten van drie hoog (de eerste stapel naast de interface). Heb je er meer of
minder, verander dan `chests = 4`. Hij heeft een **RC Robot Arm** nodig: `look()`, `stow()` en `scan()` gebruiken
`arm_up()`. Zonder arm kijkt hij alleen in de onderste kist van elke stapel: dan is `car.blocked` waar en staat op zijn
scherm waarom.

```
chests = 4

when ordered("fetch"):
    turn_right()
    steps = 0
    while steps < chests and order.left > 0:
        forward(1)
        steps = steps + 1
        turn_left()
        look()
        turn_right()
    go_home(steps)
    if car.items > 0:
        put()

when ordered("store"):
    take(order.item, order.count)
    turn_right()
    steps = 0
    while steps < chests and trunk.count(order.item) > 0:
        forward(1)
        steps = steps + 1
        turn_left()
        stow()
        turn_right()
    go_home(steps)
    if car.items > 0:
        put()

def go_home(int steps):
    if steps > 0:
        back(steps)
    turn_left()

def look():
    grab()
    arm_up()
    grab()
    arm_up()
    grab()
    arm_down(2)

def grab():
    if item(order.item) in chest():
        take(order.item, order.left)

def stow():
    drop()
    arm_up()
    drop()
    arm_up()
    drop()
    arm_down(2)

def drop():
    if trunk.count(order.item) > 0:
        if item(order.item) in chest() or (not order.known and chest.items == 0):
            put(order.item)
```

Halen: hij rijdt de gang in, kijkt bij elke stapel in de drie kisten (`look`), neemt wat hij nog mist, en stopt zodra
hij genoeg heeft. Thuis legt hij het in de interface. Opbergen: hij legt het bij dezelfde soort, of, als die nog nergens
ligt, in de eerste lege kist. Wat hij niet kwijt kan (alles vol), brengt hij terug naar de PICK-UP-vakjes.

Zonder sensors weet een nieuwe interface nog niet wat er in je kisten ligt, en dan kun je niets bestellen. Zet deze
functie erbij (in hetzelfde RC program; laad het daarna opnieuw op de auto) en je hebt een knop **scan** op het scherm
van de auto: hij rijdt de gang af, kijkt in elke kist, en daarna weet de interface alles (met zijn arm ook de kisten
erboven):

```
def scan():
    turn_right()
    for i in range(chests):
        forward(1)
        turn_left()
        check()
        arm_up()
        check()
        arm_up()
        check()
        arm_down(2)
        turn_right()
    back(chests)
    turn_left()
```

Dit is maar één manier: met `order.x` rijd je recht naar de goede kist, en met twee auto's verdeel je de gang.

**De RC-Charger.** Een platte plaat op de vloer die aan je **stroomnet** hangt (een Power Cable of een generator
ernaast). Staat er een RC Car op, dan laadt hij zijn Energy Cell met 50 FE per tick, en gloeien zijn gele strepen. Zet
hem op de plek waar je auto thuis staat: dan is zijn cel nooit leeg.

**Goed om te weten.**
- De interface en de sensors zijn **netwerkblokken**: een netwerkkabel sluit erop aan en ze kunnen aan een router. Staat
  er ook een Security Core in dat netwerk, dan is dat geen probleem; nodig is het niet.
- Een trechter haalt niets uit de interface en legt er niets in: alleen jij en je gekoppelde auto's.
- Breek je de interface af, dan vallen de spullen uit zijn vakjes op de grond; zijn naam gaat mee in het item, de lijst
  van wat hij wist niet.
- Bij een oven of een ander blok met kanten ziet de auto alleen de vakjes van de kant waar hij voor staat (bij een oven
  van opzij: de brandstof), net als een trechter. Een sensor telt alles.
- Er kunnen 16 bestellingen tegelijk wachten of lopen; de laatste zes die klaar zijn blijven in de lijst staan.
- Het scherm: de bestellingen en de auto's verversen elke tick, de lijst van wat er in je opslag zit vier keer per
  seconde (bij een opslag van meer dan 500 soorten één keer per seconde).
- De getallen staan in `config/imttech.toml` onder `[rcCar]`: `chestCost` (5), `armCost` (5), `padRate` (50) en
  `mayUseChests`.

### Training zoals Rookie squad
Zoals in een trainingskamp: je laat je eigen beveiliging op jezelf (of een vriend) schieten, met
**trainingsschoten** die geen schade doen. Je start en stelt hem in met de app **Training** op de desktop van je
beveiligingskern (ook op afstand, met je Hacking Laptop). Sinds hoofdstuk 154 zijn de blokken Training Start, Training
Goal en Training End weg; ze waren overbodig geworden. Oude blokken in een wereld verdwijnen als je de nieuwe versie laadt.

**Name** is hoe de training heet in je diagrammen (bijvoorbeeld Bootcamp), **Kind** een gewone *Training* of een oefening
(zie onderaan), **Shots** is *Training shots* (geen schade) of *Lethal* (echte schade), **Lives** 1 tot 10 (alleen bij
Training shots: Lethal duurt tot je doodgaat), en **Time** geen limiet tot een uur. Op **Start** klikken: de training
begint, en jij bent de **trainee**. I.M.T telt af (3, 2, 1) en zegt "go!". **Stop** stopt hem.

**Het doel (end goal).** Het einde van de training bepaal je zelf in je serverdiagram. Het gewone doel is een
**netwerkknop** met de naam `endgoal`:

```
when button("endgoal"):
    raportLog("Reached the vault")
    endGame()
```

`endGame()` beëindigt de training van deze kern: de trainee is geslaagd en het rapport komt vanzelf. `raportLog("tekst")`
zet een regel in het rapport (hooguit 50 regels van 200 tekens; je ziet ze in het logboek en achter het rapport in de app
Training). Allebei doen niets als er geen training loopt. Je kunt ze overal gebruiken waar een `when` je server aanroept,
dus ook bij een lezer, een hendel of een timer.

Alleen de eigenaar van de basis, zijn team en vertrouwde spelers starten een training of
stellen hem in. Anders kon een inbreker je verdediging op trainingsschoten zetten. Per kern loopt er één training
tegelijk. In creative schiet er niemand op je.

**Een treffer.** Elk schot van je beveiliging op de trainee telt: torentjes, laserwanden, robots en security
drones. Met trainingsschoten doet het geen schade, maar er is een blauwe flits rond je lijf en een zachte "zap",
je bent een seconde trager en je verliest een leven (onderaan staat "Hit by Trainer 1: 4 lives left"). Torentjes schieten dan alleen hun laser,
geen raketten. **Lethal** doet echte schade en telt als treffer, maar kost geen leven: de training duurt tot je
doodgaat (of het doel haalt, de tijd om is, of iemand hem stopt). In je diagrammen is `lives` dan 1 zolang je leeft.
Op Peaceful doen robots en torentjes geen schade (net als monsters): kies daar Training shots. Eén schot is één
treffer: vlak na een treffer telt een volgende even niet mee. Robots en drones mogen de trainee raken, ook als PvP
uit staat (hij koos er zelf voor).

**Golven: squads.** In de app **Robots** heeft elke robot en drone een knop **Squad**. Typ een naam, bijvoorbeeld
"Wave 1" (leeg = geen squad); de knop zegt dan "Squad: Wave 1". Overal waar in een diagram een robotnaam mag
staan, mag ook een squad staan: `activate("Wave 1")`, `deactivate("Wave 1")` en `order("Wave 1", "attack", x, y, z)`
gaan naar de hele squad tegelijk. `when squad_down("Wave 1"):` begint als elk lid neer ligt (de Ion Blaster), geen
stroom meer heeft of kapot is. `active("Wave 1")` zegt hoeveel er nu aan staan en rechtop. Met het filter
`"trainee"` (`write(facePin, "trainee")`) ziet een robot of drone alleen de trainee, en alleen zolang de training
bezig is. Zijn programma moet dan wel zijn Scan lezen (`read(scanPin)`, zie "Je Scan moet je lezen"): anders ziet hij
ook de trainee niet, en schiet een wapen dat aan staat recht vooruit. Een robot of drone die tijdens de training
neergaat, blijft liggen tot hij voorbij is.

Je diagram stuurt de golven:

```
when training_started("Bootcamp"):
    say("Good luck, " + trainee)
    activate("Wave 1")

when squad_down("Wave 1"):
    activate("Wave 2")

when training_ended("Bootcamp"):
    if passed:
        say(trainee + " passed")
```

Ook `when training_hit("Bootcamp"):` bestaat. Daarin, en in de andere twee, ken je `trainee` (zijn naam), `lives`,
`hits` en (na het einde) `passed`. In de Browser staat een tutorial **Training result**.

**Een treffer in je diagram.** `when training_hit("Bootcamp"):` kent `trainee`, `lives` en `hits`, en mag je robots en
squads aansturen:

```
when training_hit("Bootcamp"):
    say("You're hit, cadet")
    if lives == 0:
        deactivate("Wave 1")
        deactivate("Wave 2")
```

**Het einde.** De training stopt als:
- de levens op zijn (mislukt);
- jouw diagram `endGame()` aanroept, bijvoorbeeld met de knop `endgoal` (geslaagd);
- de tijd om is: heeft je server geen `when button("endgoal"):`, dan ben je geslaagd (je hield het vol), met zo'n when
  niet (je moest het doel halen);
- de trainee doodgaat, uitlogt of het gebied van de kern verlaat (mislukt);
- iemand hem stopt (de app Training).

Dan staan de robots die neer lagen op en gaan ze uit (naar hun dock), en geeft I.M.T het rapport aan de
trainee en de eigenaar: "Training Bootcamp: Senne reached the goal after 2:14 (1 hit: Guard 1 x1; 2 robots down)".
**Er wordt niets teruggezet**: wat kapot ging, blijft kapot.

**De app Training** op de desktop: bovenaan de training die nu bezig is (wie, trainingsschoten of lethal, levens of
bij lethal je gezondheid, treffers, hoe lang al), met een knop **Stop**; daaronder de rapporten van alle trainingen (PASSED, FAILED
of STOPPED, hoe lang, en wie er raakte). Hoofdstuk 155: er is geen limiet meer; `maxReports` 0 (de standaard) bewaart ze
allemaal, en elk rapport neemt wat opslag in de kern in, net als de logs. Rechts naast **REPORTS** staan de knoppen
**Training** en **Spy drone**: Spy drone toont de rapporten van je spydrone-opdrachten (datum, doelwit, aantal regels), en een
klik op een rij opent het hele logboek binnen de app (**Back** gaat terug). Zo'n rapport komt vanzelf op de kern waarmee je
bril verbonden is, zodra de opdracht eindigt ("Report saved on ...").

De getallen staan in `config/imttech.toml` onder `[training]` (`countdownSeconds`, `hitCooldown`, `slowTicks`,
`maxReports` (0 = geen limiet)).

**Een training starten vanaf je laptop (sinds 28 november).** Een inbraakoefening moest je vroeger starten bij het Training
Start-blok, en dat stond in je basis: je kon dus niet buiten beginnen. Nu staat in de app **Training** op de desktop van
je kern, als er geen training loopt, een startregel: vier knoppen (de soort: Training, Break-in drill of Break-out drill;
trainingsschoten of Lethal; de levens; de tijdslimiet; een klik kiest de volgende) en rechts **Start**. Wie op Start
klikt, is de trainee. De desktop open je ook op afstand met je **Hacking Laptop** (rechtsklik in de lucht, het IP en het
wachtwoord van je kern): ga buiten je basis staan, log in, klik Start, en na het aftellen begint de oefening daar. De
app begint met de instellingen van de laatste training en onthoudt wat je kiest. Alleen
de eigenaar van de basis, zijn team en vertrouwde spelers mogen starten.

**Inbraak- en uitbraakoefening.** Hoe moeilijk is het om tot bij je kern te geraken en hem te hacken, of om uit je
gevangenis te ontsnappen? In de startregel van de app Training kies
je bij **Kind** niet *Training* maar
**Break-in drill** of **Break-out drill**. Dat kan alleen in survival. Na het aftellen behandelt je hele basis jou
als **indringer**, ook als het je eigen basis is:
- je torentjes, laserwanden, oude patrouilledrones, robots en security drones schieten op je (met trainingsschoten
  kost een treffer alleen een leven; ook zonder PvP), en een robot met het filter `"strangers"` ziet je (als zijn
  programma zijn Scan leest, zoals altijd); je eigen I.M.T-drones zijn dan ook indringers, en die krijgen wel echte
  schade (trainingsschoten gelden alleen voor jou);
- in je zone bouw of sloop je niets (behalve de vrije klimblokken en een Remote Frag, zoals elke indringer), en je zone verandert
  je niet;
- je apparaten (robots, de laserzender, lezers...) stel je niet in, je desktop gaat niet open (ook niet op afstand),
  en met je bril schakel je de relais van je basis niet (I.M.T: "Your base does not obey you during the drill");
- de keycards die je bij het begin bij je had, werken niet ("not valid here"); een kaart die je onderweg vindt of
  steelt, wel.

Een **inbraak** is geslaagd als je de kern hackt: zet de Hacking Laptop op je eigen kern (dat mag nu) en speel de
terminal uit. De kern blijft van jou, je krijgt de laptop terug, en het rapport zegt hoe lang het duurde: "Break-in
drill Vault: Senne hacked the core after 4:12 (closest 0 blocks from the core; 1 hit: Guard 1 x1)". Haal je het niet,
dan zegt het hoe dicht je bij de kern kwam. Een **uitbraak** is geslaagd als je de knop `endgoal` buiten je cel indrukt
(met `when button("endgoal"): endGame()` in je server; zonder zo'n when begint hij niet). De tijd uitzitten is bij een oefening niet genoeg. Naar creative
gaan stopt de oefening. Daarna is alles meteen weer gewoon: niets wordt teruggezet, wat kapot ging, blijft kapot.

### Torens en bunkers uit kamers
Sinds 4 november is elke DLA Tower in de wereld anders: de mod stapelt hem uit losse
**kamers**. De lobby (met het plein) ligt altijd onderaan; de lasergang, de kluis, het penthouse en het dak
altijd bovenaan. Daartussen komen **5 tot 8 verdiepingen** in een willekeurige keuze en volgorde: het lab,
het archief, de hangar, de woonverdieping, en zes nieuwe (de sportzaal, de kas, de bioscoop, het zwembad,
het museum en de serverzaal). De beveiligingsverdieping met de kern zit er **altijd** bij (anders valt er
niets te hacken), en sinds 6 november ook de **generatorkamer**. De liftkoker loopt door alle verdiepingen, en
in zijn koperen zuil zit een kabel die alles aan de generatorkamer hangt, in welke volgorde de verdiepingen
ook liggen.

**De generatorkamer** voedt de hele toren: achter obsidiaan staan vier reactorcellen (een warmtegenerator in een
ring van lava, achter glas), de **stroomkast** (trek je die eruit of knip je zijn kabels door, dan valt alles
uit: de torentjes, de lasergang, de kluis) en een echte serverkast waarop het diagram van DLA draait. De
enige doorgang is een **poort van rayshields** met ernaast de keycardlezer "Power door". Erin kom je op drie
manieren: hack de kern (dan is de poort van jou: zet hem uit in Devices), of versla een **bewaker** (de soldaat
in de lobby of die voor de poort) en houd zijn **staff-keycard** tegen de lezer (het diagram "Generator room"
zet de poort acht seconden uit; een andere kaart geeft alarm), of zoek de **zwakke plek**: het luik "VENT 3B"
van gebarsten tegels in de oostmuur hak je in seconden weg, obsidiaan niet. Elke zender van de poort slopen
kan ook. De bordjes in de kamer en het briefje `/home/dla/power.txt` op de kern vertellen het je zonder
het letterlijk uit te leggen; na het hacken zie je het diagram in de app Logic en heten de zenders "Power
gate" in Devices: zo werken lezers, groepen en diagrammen ook bij jou.

Sinds 7 november bewaken **DLA's robots** de lobby en de beveiligingsverdieping: op vier **Robot Docks** zet
DLA's kern guard robots in de squad "Tower guards" met het programma **"Tower guard"**, in dezelfde taal als
jouw robots. Zo'n robot loopt rondjes en leest elke halve seconde zijn Scan (`read(scanPin)`; zijn Battle-hoofd kijkt
22 blokken ver, alleen naar voren). Ziet hij iemand, dan loopt hij niet verder; is zijn meter vol, dan gaat zijn laser
aan en meldt hij één keer "contact" (opnieuw pas als zijn meter weer leeg was). `when heard` gaat kijken (als hij
niemand ziet), `when body_seen` meldt "man down". DLA's tweede diagram **"Security"** geeft op zo'n melding alle
robots ("Tower guards") en drones ("Tower drones") de opdracht "alarm" met de plek van de melder. Hack de toren en je
leest het allemaal in de app Logic, en de robots en drones zijn dan van jou. Tot 17 november meldde `when spotted`
"contact"; een robot die nog DLA's oude programma draait (uit een oude wereld, ook als je hem al hackte), krijgt
het nieuwe vanzelf als hij geladen of weer neergezet wordt.

De bunker net zo: de ingang vooraan en de kluis achteraan liggen vast; daartussen **3 tot 6 zalen** (de
reactorkamer met de stroomkast altijd; verder de grote hal met de slaapzaal, de wapenkamer, het lab, de
cellen, de garage, de kantine en de radiokamer). Hoe langer de bunker, hoe meer berg er nodig is: past hij
niet, dan probeert de mod het met een zaal minder. Door elke zaal lopen twee kabels (in het plafond van de
hoofdgang voor de laserwanden, in de vloer voor de torentjes), zodat de reactor alles voedt. Tot 1 december deed
hij dat niet: in de reactorkamer ontbrak één stukje kabel, dus de kern, de torentjes en de laserwanden van elke
bunker uit zalen hadden geen stroom. Een bunker die al in je wereld stond, krijgt die stukken kabel er één keer bij
zodra zijn kern weer geladen wordt (daarna niet meer: knip je er een door, dan blijft hij door); dan gaan zijn
torentjes en laserwanden ook aan.

De klassieke toren en bunker in één stuk bestaan nog (`dla_tower.nbt`, `dla_classic_bunker.nbt`): die zie
je in de showcase. De kamers bewerk je in de bouwwereld (`python tools/bouwwereld.py`, `/bw save`) en
de bunker-kamers ook. Ze staan in `data/imttech/structure/tower/` en `bunker/`.

#### Gereedschap in de bouwwereld (versie 2.32)

`/bw` geeft de hele lijst. Nieuw sinds 2.32:

- **Omtrek** (`/bw outline`, standaard aan): elke kamer heeft dunne lijnen die je door alles heen ziet. Vanuit de
  hoek van de kamer wijst **rood** naar width, **groen** naar height en **blauw** naar depth; sta je in of naast een
  kamer, dan staan de maten erbij. In die richtingen komt er bij een resize ruimte bij (of gaat er af).
- **Resize**: `/bw resize dla_bunker storage 11 6 11`, of zonder naam voor de kamer waar je in staat:
  `/bw resize 11 6 11`. De kamer verhuist naar het eind van haar straat (jij gaat mee); `/bw save` bewaart haar.
- **Kabels**: `/bw xray` toont alle kabels door muren heen (een kabel in de lucht is rood), `/bw cables [kamer]`
  noemt de losse, `/bw cable <power|network|poe> <van> <tot>` legt ze en `/bw cable clear <van> <tot>` haalt ze weg.
- **Zonder kijken**: `/bw nameat <plek> <naam>`, `/bw groupat <plek> <groep>`, `/bw run <kamer> <commando>` (met
  `~x ~y ~z` vanaf de hoek van de kamer), `/bw hang <plek> <x> <y> <item>` (aan een pegboard) en
  `/bw program <kamer> <naam> <bestand>`.
- **De kern van een heel gebouw**: kies in `/bw gui` een gebouw en klik **Program (security core)** (of typ
  `/bw core dla_bunker`). De desktop van de kern gaat open in de app Logic, waar je ook staat, met ook de apparaten
  met een naam uit de andere kamers. Sluit je de desktop, dan wordt de kern in zijn kamerbestand bewaard (alleen de
  kern, niet de rest van de kamer). Een programma met een fout erin wordt niet bewaard.

#### De bunker, tweede ronde (versie 2.32)

Deuren van één blok dik met een lezer buiten (OUT) en binnen (IN), elke kabel in een muur, vloer of plafond, een
dichte trap, camera's midden aan het plafond, een eigen kluiskamer, een grotere serverkamer en wapens aan de
pegboards. De generatorkamer, serverkamer en kern zitten er altijd; de andere zijkamers komen uit een pool. De
bewakers heten overal in het spel **DLA** (Dark Locked Affiliation), en de kern heeft een eigenaar als "DLA-4821".

### De DLA-bunker
Ergens in de bergen heeft DLA een geheime basis uitgehakt. Je
vindt hem in bergachtige streken (pieken, sneeuwhellingen, bosjes op de berg, winderige heuvels):
een uitsparing in een rotswand met een betonnen gevel en het rode DLA-embleem. Er is geen
kaart naartoe: je moet hem zelf vinden.

Wat je binnen tegenkomt:
- **Bij de deur** twee DLA-torentjes; daarna een gang met een controlepost.
- **De grote hal**: zuilen, kratten met voorraden (buskruit, ijzer, redstone, soms raketten),
  DLA-vaandels, soldaten en een torentje op een verhoging.
- **Links de slaapzaal** (bedden, kisten met wat soldaten bij zich hebben, soms een
  DLA-onderdeel), **rechts de reactorkamer**: twee warmtegeneratoren in een bak lava, en in de
  hoek de **stroomkast**, bewaakt door een soldaat en een torentje. De kast heeft een schakelaar
  voor de laserwanden (boven) en een voor alle DLA-torentjes (onder; hun kabels lopen door de
  vloer van de hele bunker).
- **De kluisgang** met twee rode laserwanden. Die krijgen hun stroom van de reactor, via de
  kabel onder het plafond van de hal. **Zet ze uit in de stroomkast, sloop de generatoren of
  knip de kabel door**, en ze gaan uit. (Of graaf je eromheen: het is een berg.)
- **De kluis**: twee kisten met altijd 2 à 3 **DLA-onderdelen**, en verder diamanten, goud,
  raketmunitie, computerchips en soms een raketpakket. Plus twee torentjes en een cryo-cel.

Er staan acht soldaten en vijf torentjes; zonder harnas is dat pittig. Soldaten komen niet
terug als je ze verslagen hebt, dus de onderdelen zijn niet eindeloos te halen.

### De e-chest hack: het Soul Crystal, de Blood Drop en het End Lab (hoofdstuk 164)
Magie en technologie samen: tien seconden lang ben je een andere speler, en een ender chest die je dan opent, is de
zijne. Alle getallen staan in de config onder `[crystal]` (en de stroom van de lasers onder `[power] focusLaser`).

**Wat je nodig hebt**
- Een **Soul Crystal**. Daar is geen recept voor: het ligt in de machine in de kluis van het **End Lab** van DLA's
  Industries, op een buitenste eiland van de End (zie hieronder). Elk lab heeft er één.
- Een **Blood Drop** van de speler die je wil zijn. Die zit alleen in het **lichaam van een speler die door een andere
  speler gedood is** (de laatste klap, of de speler die hem net daarvoor raakte, zoals "was slain by" in de chat). In het
  scherm van het lichaam staat rechtsboven, naast de rugzak, een rood vakje: klik erop en sta **3 seconden** stil, dan
  heb je de druppel ("Blood Drop (naam)"). Er zit er maar één in, en iedereen mag hem halen, ook de eigenaar zelf (zo
  ruim je je eigen bloed op). Een lichaam met bloed blijft **10 minuten** liggen, ook als het verder leeg is; met
  keepInventory laat een gedode speler een lichaam achter met alleen het bloed erin (zijn spullen houdt hij).
- **De machine**: een **Crystal Cradle** met aan elke kant (noord, oost, zuid, west) een **Focus Laser**, op dezelfde
  hoogte, hooguit 4 blokken lucht ertussen, met de lens naar de cradle (de lens wijst van je af als je hem neerzet), elk
  op stroom: **100 FE per tick per laser** zolang de machine aan staat; één warmtegenerator in een ring van lava houdt
  hem draaiende. De machine in het End Lab is compleet en heeft zijn eigen stroom. Wie een kristal heeft, kan er ook
  thuis een bouwen (recepten met titanium, obsidiaan, een diamantblok en een DLA Circuit; de laser met een laserzender).
  De cradle en de lasers zijn zo sterk als obsidiaan en overleven hun eigen ontploffing.

**Hoe het gaat**
1. Rechtsklik met het kristal op de cradle: het zweeft boven de schaal. **Rechtsklik** op de cradle: machine aan (ook
   met iets anders in je hand dan een kristal of bloed). Boven je werkbalk lees je wat hij doet.
2. De vier lasers schijnen op het kristal. Is het niet vol, dan gaat hun stroom erin tot het **1 000 000 FE** bevat (met
   100 FE per laser per tick ruim twee minuten); een vol kristal (zo ligt het in het End Lab) is na **6 seconden** richten
   geladen. Ontbreekt een laser of is er geen stroom, dan moeten ze zich opnieuw richten; wat er al in zit, blijft erin.
3. Geladen: **gooi de Blood Drop in het kristal** (Q, vlak boven de schaal) of rechtsklik ermee.
4. Het kristal neemt het bloed op (**4 seconden**). Dan valt het lot: met **70 %** kans wordt het **onstabiel**: het
   wordt rood en piept steeds sneller. Je hebt dan **3 seconden** om de machine **uit te zetten** (een rechtsklik, wat je
   ook vasthoudt, of de stroom eraf): dan gebeurt er niets, maar het kristal is kapot en je hebt een nieuw nodig. Doe je
   niets, dan **ontploft** het (zo hard als een geladen creeper).
5. Blijft het stabiel, dan begint de **Soul Link**: bovenaan je scherm staat een paarse balk met zijn naam en de
   seconden. **10 seconden** lang ben je ook die speler:
   - **een ender chest opent zijn kist**: wat je eruit haalt, is bij hem meteen weg. Is hij offline, dan lezen we zijn
     kist uit zijn spelersbestand op de server (en schrijven elke verandering meteen terug; logt hij in terwijl jij kijkt,
     dan gaat jouw scherm dicht);
   - **alles wat aan hem hangt**: zijn beveiligingskern (de desktop gaat voor je open als voor de eigenaar), zijn zone,
     zijn torentjes en robots schieten niet op je, zijn laserzenders, lezers, Computers, relais, kasten, RC Cars en
     koepel mag je instellen: echt alles wat hij zou kunnen, en wat je doet, blijft. Maar alleen op zijn eigen kern en
     apparaten: een willekeurige andere kern blijft dicht. Je blijft ook jezelf.
   - hij **merkt er niets van**: geen melding, geen geluid.
   - het **kost je 1 hart per seconde**, dwars door je harnas (met volle levens heb je na 10 seconden nog één hart). Je
     hebt het zelf in de hand: zet de machine uit en het stopt.
   Na afloop gaan zijn ender chest en de desktop van zijn kern dicht, en de machine uit. Het kristal is nog heel, maar
   **zijn kracht is weg**: laat het in een draaiende machine weer opladen tot 1 000 000 FE (een balkje onder het kristal en
   de tooltip tonen hoe vol het is; de lading blijft in het kristal als je het eruit haalt). Een volgende poging heeft weer
   70 % kans op onstabiel.

**Het End Lab** (alleen op de buitenste eilanden van de End, verder dan 1100 blokken van het midden, zeldzamer dan een
End City; `/locate structure imttech:end_lab`). Muren, dak en vloer van obsidiaan. Voor de poort loopt een **bewaker met
een staff-kaart** op zak; de poort is een rayshield met ernaast de lezer **"Lab door"**: een staff-kaart zet hem acht
seconden uit (het diagram "Lab door" van de kern). Twee torentjes op het dak. Binnen de **hal** met labtafels, kisten,
twee soldaten en twee bewakersrobots van DLA; links de **controlekamer** met de beveiligingskern (hack hem met de
Hacking Laptop zoals in de toren, en het hele lab is van jou), rechts de **generatorkamer** achter obsidiaan (één zwakke
plek: het luik "VENT 7" van gebarsten tegels), in het midden de **lasergang** met vijf rijen rayshields, en achteraan de
**kluis** achter de rayshield "Vault gate" (zonder lezer: hack de kern, knip de draden door met de Bypass Kit, of neem de
stroom weg). In de kluis staat de machine met het kristal, twee ender chests, vier torentjes en een kist. Let op: wie de
stroom stuk maakt, zet ook de machine uit (en de kern kun je dan niet hacken).

### Wapens: granaten, de Remote EMP, de Remote Frag en lasergeweren
Robots zijn sterk; dit zijn de wapens om ze aan te pakken (hoofdstuk 35). Alle getallen staan in de config onder
`[weapons]`.

**De EMP Grenade (een bol) en de Sticky EMP Grenade (een halve bol).** Rechtsklik gooit er een; met sneak gooi je
hem zachtjes onderhands (de bol rolt dan over de vloer). De bol stuitert tegen muren en rolt verder, en gaat 3 seconden
na het gooien af. De sticky plakt op het eerste wat hij raakt (een muur, de grond, een robot, een drone of een speler;
op een wezen gaat hij mee) en gaat 2 seconden later af. Ze piepen steeds sneller en hun lampje knippert. Een EMP doet
**geen schade aan de map**: alles wat elektrisch is binnen 5 blokken valt 20 seconden uit en gaat daarna vanzelf weer
aan:
- guard robots en security drones vallen neer (zoals met de Ion Blaster); je eigen drones, raiddrones en de drones van
  de toren zakken naar de grond met hun lampjes uit (een vervoerdrone zet wie eronder hangt eerst neer, met een
  noodlanding);
- turrets laten hun loop hangen, camera's geven geen beeld, keycardlezers en codepanelen doen niets;
- een kabel die **open** ligt geeft even geen stroom door, dus alles erachter heeft geen stroom. Een kabel **in een
  muur** is beschermd;
- het harnas en de bril van spelers in de buurt (ook jijzelf): niet vliegen, geen laser cannon, en in je bril ruis met
  "EMP DETECTED"; daarna start de bril opnieuw op.
Rayshields, laserbruggen, koepels en lampen merken niets, en een schildkoepel beschermt wat erin staat tegen een EMP
van buiten. Recept: 4 ijzer, 2 koper, 2 redstone en een Computer Chip = 2 EMP Grenades; een EMP Grenade met een
slijmbal = een Sticky EMP Grenade.

**De Frag Grenade en de Sticky Frag Grenade** zijn kopieën als explosief: ze vliegen, stuiteren, plakken en piepen net
zo (legergroen met een oranje band en rode lampjes), maar ontploffen en geven geen EMP. Op een stenen muur blazen ze
het blok eruit waar ze tegen zitten; de blokken eromheen krijgen barsten (zie "Inbreken met frags" hierboven). Recept: 4
ijzer, 4 buskruit en een TNT = 2 Frag Grenades; met een slijmbal erbij een Sticky.

**De Remote EMP en de EMP-trigger.** Een Remote EMP plak je tegen een vloer, muur of plafond. Heb je een **EMP Trigger**
bij je, dan hoort hij meteen bij die trigger (anders: rechtsklik met de trigger op de Remote EMP). **Rechtsklik** met
de trigger laat al zijn Remote EMP's tot 128 blokken ver afgaan, kort na elkaar: een gewone EMP-puls, en dan is hij op.
**Sneak + rechtsklik**: hoeveel er bij hem horen en hoeveel in bereik zijn. Zo zet je bijvoorbeeld de open kabels van
een stroomnet uit wanneer jij wilt. Iedereen kan een Remote EMP eraf trekken, en je mag hem ook in de zone van een
ander plakken. Recept: een Sticky EMP Grenade, een redstonefakkel en een koperstaaf = een Remote EMP; de trigger maak je
van een redstonefakkel, ijzer, een Computer Chip en een knop.

**De Remote Frag en de Frag Trigger** (in plaats van C4). Een Remote Frag is een Sticky Frag met een antenne: plak hem
tegen een vloer, muur of plafond (ook in de zone van een ander) en laat hem afgaan met je **Frag Trigger**, precies
zoals de Remote EMP met zijn trigger: plak je hem met de trigger bij je, dan hoort hij erbij (anders: rechtsklik met de
trigger erop); **rechtsklik** = al zijn Remote Frags tot 128 blokken ver gaan af, kort na elkaar; **sneak +
rechtsklik** = hoeveel er bij hem horen. Met de trigger in je hand zie je rode bordjes "FRAG" boven je ladingen. Hij is
zo sterk als een Sticky Frag (één blok steen per frag), en net als C4 vroeger: kapotslaan kan niet, een **schaar**
knipt de draad door, en op de zone van een ander gaat het **alarm** af. Met sneak + een lege hand haal je hem eraf
terwijl hij scherp blijft (zie "Een Remote EMP of Remote Frag verplaatsen" hieronder). Een EMP Trigger laat nooit een Remote Frag
afgaan, en andersom. Recept: een Sticky Frag Grenade, een redstonefakkel en een koperstaaf = een Remote Frag; de Frag
Trigger maak je van een bliksemafleider, ijzer, een Computer Chip en een stenen knop (het recept van de oude detonator).
C4 en detonators uit een oude wereld worden vanzelf Remote Frags en Frag Triggers.

**Granaten oprapen en teruggooien** (hoofdstuk 69). Ligt er een scherpe granaat bij je (een bal, een sticky op een muur,
of een sticky op een speler, robot of drone)? **Rechtsklik erop**, wat je ook vasthoudt (ook een geweer): hij zit in je
hand. Wat je vasthield, gaat in je holster, een sling-vakje of een pouch als het daar past, anders valt het op de grond.
**De lont loopt door**: de granaat glimt, piept, en onderaan je scherm staat hoeveel seconden hij nog heeft ("Live EMP
Grenade: 1.6 s!"). Rechtsklik gooit hem terug met de rest van zijn lont, **Q** laat hem vallen (dan rolt of plakt hij
weer), en wacht je te lang, dan gaat hij bij jou af. Plakt er een sticky op **jou**, dan trekt je eerste rechtsklik hem
eraf. Een smokebom die al rookt raap je niet op. Een scherpe granaat past niet in je pouch, op een Pegboard of in een
shulkerdoos; in een kist blijft hij scherp (wie hem eruit haalt, krijgt hem meteen af).

**Een Remote EMP of Remote Frag verplaatsen** (hoofdstuk 69). **Sneak + rechtsklik met een lege hand** haalt hem eraf
("Live Remote Frag"). Hij blijft **scherp** en van zijn eigenaar, aan diens trigger: hang je hem ergens anders op, dan
weet die trigger waar hij nu hangt, en drukt de eigenaar, dan gaat hij af waar **jij** hem ophing. Heb je hem nog bij
je (of ligt hij op de grond) als hij drukt, en ben je in bereik, dan gaat hij daar af. Wil je hem zelf houden: hang hem
op en knip de draad door met een schaar (een Remote Frag), of trek een Remote EMP eraf door hem kapot te slaan. Haalt
iemand een Remote Frag van jouw zone, dan verdwijnt het rode bordje, staat het in het logboek, en hoort de eigenaar het.

**De Smoke Grenade (een bol).** Na 2 seconden sist hij en groeit er een wolk van 4,5 blokken die 18 seconden blijft.
De rook gaat **niet door blokken**: hij stroomt om muren heen en blijft binnen, glas en een dichte deur houden hem
tegen, en door een open deur komt er maar een beetje naar buiten. Robots, turrets, drones en DLA-soldaten kijken er
niet doorheen (en schieten dus niet), en een camera die in de rook kijkt, ziet grijs. Grijs, of met een **kleurstof** erbij (los in het raster) in elke kleur. Recept: 2 ijzer, 2 buskruit
en kolen = 2 Smoke Grenades.

**De Flashbang (een bol).** Gaat na 1,6 seconden af met een felle flits en een harde knal. Elke speler die de flits kan
zien (tot 20 blokken, geen muur ertussen) krijgt een wit scherm en een piep in zijn oren, en hoort de rest even gedempt;
recht ernaar kijken = 5 seconden helemaal wit, wegkijken veel minder. Ook jijzelf. Robots, turrets, drones en monsters
merken er niets van. Recept: 2 ijzer, 2 buskruit en glowstone = 2 Flashbangs.

**De Poison Grenade (een bol) en het gasmasker** (hoofdstuk 160). Een gifgroene bol die stuitert en rolt zoals de
smokebom; na 2 seconden sist hij en komt er gifgas uit, 20 seconden lang. Het gas gaat net als rook **niet door
blokken** (muren, glas, een dichte deur of een luik houden het tegen), maar het vult een vaste hoeveelheid lucht: 450
blokken. Een dichte kamer die kleiner is, loopt dus helemaal vol; in de open lucht wordt het een bol van zo'n 4,7 blokken,
en door een lange gang komt het hoogstens 12 blokken ver. Je ziet het als een dunne groene waas (je kijkt erdoorheen, een
camera ook; alleen rook houdt het zicht van robots tegen). Wie met zijn hoofd in het gas zit zonder werkend gasmasker,
krijgt **elke seconde 1 hart schade**, ook tot hij dood is ("choked on poison gas"); je harnas, een schild en betoveringen
helpen niet, en je hartjes worden groen. Het gas kiest geen kant: het raakt jou en je vrienden ook. Machines (robots,
drones, de RC Car) en wezens die immuun zijn voor gif (zombies, skeletten, spinnen) merken niets; de DLA-soldaten,
bewakers, dieren en dorpelingen wel. Recept: 2 ijzer, 2 buskruit en een spinnenoog = 2 Poison Grenades.
- **Het gasmasker** draag je in een **eigen vakje**, links naast je helm (in je inventaris net buiten het scherm, boven het
  vest-vakje; met Curios in het slot "head"). Zo kun je je bril, een helm en het masker tegelijk dragen. Rechtsklik met het
  masker zet het meteen op. Zolang de filter niet op is, doet het gas je niets; onderaan je scherm staat hoeveel filter je
  nog hebt.
- **De filter** raakt alleen op terwijl je in het gas staat: 120 seconden gas. Het balkje onder het masker toont hoeveel er
  nog over is. Is hij op, dan beschermt het masker niet meer tot je er een nieuwe **Gas Mask Filter** in steekt: klik de
  filter op het masker (in je inventaris of op het maskervakje), of rechtsklik met de filter als je het masker draagt. De
  oude filter gooi je weg; een volle filter vervang je niet.
- Recepten: een filter = 2 ijzerklompjes, 2 papier en houtskool (= 2 filters); een gasmasker = 2 leer, 3 polymeer, een
  ijzerstaaf en een filter (een nieuw masker heeft een volle filter). Het masker en de filter hangen op het Pegboard, en je
  lichaam heeft na je dood een vakje voor je masker.
- In de config onder `[weapons]`: `poisonFuseSeconds`, `gasSeconds`, `gasCells`, `gasReach`, `gasDamage`,
  `gasFilterSeconds`.

**Granaten uit een dispenser** (hoofdstuk 160). Elke granaat (EMP, frag, de sticky's, smoke, flashbang en de Poison
Grenade) kan uit een gewone **dispenser** komen. Geef de dispenser een redstonesignaal en hij vuurt er een af in de
richting waarin hij kijkt, **op scherp met dezelfde lont als met de hand** (de bal 3 seconden, een sticky 2 seconden nadat
hij plakt, smoke en poison 2, de flashbang 1,6). Kijkt hij naar beneden, dan laat hij de granaat gewoon vallen. Het signaal
komt van een **I.M.T-relais** ernaast (dat geeft redstone als je het aanzet: met je bril, een diagram of een Relay Emitter
op Pulse), of van een knop, hendel, drukplaat of struikeldraad. Elk nieuw signaal = één granaat. Een dropper laat een
granaat gewoon als item vallen (niet op scherp).
- Het voorbeeld van jouw wens: iemand loopt of vliegt over je laserbrug. Je zet de brug uit, en wie met het harnas vliegt,
  valt niet. Een dispenser met een EMP Grenade in het plafond erboven: na de lont valt zijn harnas 20 seconden uit (niet
  vliegen, zijn bril ook niet), en hij valt toch. Met Poison Grenades in dispensers vul je een kamer met gas.
- Hoe hard hij gooit: `dispenserSpeed` onder `[weapons]` (0,6; naar beneden altijd zachtjes).

**De lasergeweren.** Het **Laser Pistol** (één klik = één schot), de **Laser Rifle** (knop inhouden: automatisch), de
**Laser Sniper** (één zware straal, een kijker die 4 keer inzoomt) en de **Laser Shotgun** (een waaier van stralen).
Bediening zoals TACZ:

| Toets | Wat het doet |
|---|---|
| linkerklik | schieten (de rifle: inhouden) |
| rechterklik (inhouden) | richten door het vizier: inzoomen, nauwkeuriger, langzamer lopen |
| R | herladen: een cel uit je magazijnpouch kiezen, of zonder zo een cel de cel eruit |
| U | de cel eruit (in je pouch als daar plek is, anders in je inventaris) |
| rechtsklik met een cel in je hand | de cel in het lasergeweer in je werkbalk dat er geen heeft |
| H | het geweer bekijken |

R, U en H doen alleen dit met een geweer in je hand; zonder geweer doen ze niets (tenzij je er zelf een snelactie van de bril op zette, zoals vroeger markeren, de ping en de dreigingsscan). Je kunt
ze veranderen in Opties > Besturing > I.M.T. Sprinten laat het geweer zakken, en schieten stopt je sprint. Een schot in
het hoofd doet 1,5 keer zoveel; spelers raak je alleen met PvP aan.

**De kijker van de sniper in F5.** Richt je met de sniper in derde persoon, dan kijk je door de kijker door je eigen
ogen, net als in eerste persoon (anders zag je door de kijker je eigen hoofd). Laat je los, dan sta je meteen weer in
derde persoon. Tot de kijker er is, zoomt de sniper in derde persoon niet in. Druk je F5 terwijl je door de kijker kijkt,
dan kies je in welke stand je daarna terugkomt.

**Munitie: energiecellen.** Een geweer heeft een **Energy Cell** als magazijn. Cellen stapelen niet: elke cel heeft zijn
eigen lading (het streepje onder het item). Een nieuw geweer is leeg: **rechtsklik met een cel in je hand** en hij gaat
in het lasergeweer in je werkbalk dat er geen heeft (sinds hoofdstuk 57 werkt een cel als een magazijn van de Glock; R
pakte vroeger de volste cel uit je inventaris, dat is weg). Met het geweer in je hand kiest **R** een vollere cel uit je
magazijnpouch (de oude komt op zijn plek), of haalt hij zonder zo een cel de cel eruit (in je pouch als daar plek is);
**U** haalt hem er altijd uit, en legt hem in je inventaris (sinds 28 november nooit meer in je pouch: in je pouch wissel
je, met R). Lege cellen laad je op in het **Charging Station**, in
het vak van de bril. Rechtsonder op je scherm zie je hoeveel schoten er nog in zitten en hoeveel cellen je bij je hebt.
Recepten: een cel = 4 goudklompjes, 2 glazen ruiten, 2 koper en een redstoneblok; de geweren maak je van ijzer, goud,
glas, redstone en Computer Chips (de sniper ook met een diamant en een verrekijker).

### Vuurwapens: de Glock 19 uit onderdelen
Jouw wens (hoofdstuk 52): echte, realistische vuurwapens, te beginnen met één pistool: de **Glock 19** (de zwarte Gen 3,
zoals de Umarex van de airsoftwinkel). Alle getallen staan in `config/imttech.toml` onder `[guns]`.

**Het model en de geluiden (hoofdstuk 74, in de stijl van TACZ).** De Glock is een echt 3D-model, nagemeten van een foto
van een echte Glock 19 Gen 3: afgeronde randen, een ronde loop, de uitwerpopening met het blok van de loop erin, zeven
groeven achteraan, vingergroeven en het korreltje op de greep, de rail met zijn gleuf, de slide stop, de slide lock, de
pinnen en de magazijnknop, en opschriften die je kunt lezen (GLOCK 19 / AUSTRIA 9x19 links op de slede, MADE IN AUSTRIA
rechts op het frame). Het magazijn heeft een stalen rand met lipjes, gaatjes met getallen achterop en een patroon
bovenin; **een leeg magazijn ziet er leeg uit**. De patronen en hulzen zijn op ware grootte. De geluiden zijn opnieuw
gemaakt: drie varianten van het schot, een slede die je hoort grijpen, schuren en naar voren slaan, een eigen geluid
voor de slide stop, magazijn eruit en erin, en hulzen die stuiteren. Een schot hoor je tot 32 blokken zelf en tot 128
blokken ver als een doffe knal met echo's.

**Zes onderdelen, drie materialen.** Een Glock bestaat uit een **frame** (met de greep), een **slede**, een **loop**, de
**veren** (de terugslagveer op zijn stang), een **slagpin** (een Glock heeft geen hamer) en een **trekker**. Elk
onderdeel maak je op de **Gunsmith Table** (het tabblad "Make parts", hieronder; in de crafting table kan het niet meer)
van **polymeer** (alleen het frame en de trekker, zoals bij de echte Glock), **staal** of **titanium**: polymeer uit
de Polymerizer (kool en water, zie "Stroom en kabels"), staal = een Steel Blend (ijzer + 2 kool) smelten, titanium = een Titanium Blend (2 ijzer, een
diamant, goud) smelten. Wat het kost, in het materiaal van het onderdeel: frame 4, slede 5, loop 2, trekker 3, veren 1
en 3 ijzerklompjes, slagpin 1 en een ijzerklompje. Hoe beter het materiaal, hoe kleiner de kans per schot dat het
onderdeel een punt slijt (polymeer 4%, staal 2%, titanium 0,8%), en: titanium geeft minder storingen, een titanium
loop iets meer schade, een titanium slede minder terugslag, een polymeer frame trekt en herlaadt sneller. Onder 40%
is een onderdeel versleten en geeft het steeds meer storingen; op 0% is het kapot en doet het pistool niets meer tot je
het vervangt.

**De Gunsmith Table** (staal, ijzer en een werkbank). Rechtsklik: links zie je alleen de onderdelen en pistolen uit je
inventaris, in het midden ligt het pistool groot op de tafel. **Sleep** een onderdeel naar zijn plek; kom je in de
buurt, dan licht de plek op en klikt het vast. Begin met een frame (dat is de basis); wat nog ontbreekt staat
gestippeld ernaast (de slede erboven, de loop en de veren ervoor, de slagpin erachter, de trekker eronder). Sleep een
onderdeel van het pistool af (of klik op zijn [x] rechts) en het komt met zijn conditie terug in je inventaris; het frame
kan er pas als laatste uit, en de loop, de veren en de slagpin zitten **onder de slede**: zit de slede erop, dan kun je er
niet bij (eerst de slede eraf, zoals bij een echte Glock). Scrollen op de tafel draait het pistool, rechts slepen
kantelt het. "Take the pistol" neemt het mee; een pistool uit je inventaris sleep je op de tafel om het te repareren.

**Onderdelen maken: het tabblad "Make parts"** (sinds 11 november). Bovenaan de Gunsmith Table staan twee tabbladen:
**Build** (het slepen hierboven) en **Make parts**. Alle onderdelen maak je alleen nog hier, niet in de crafting table:
die van de Glock, die van de lasergeweren (titanium en netherite), de **Gun Sling** en het **Glock 19 Magazine**. Links
kies je een wapen (de Glock 19, het Laser Pistol, de Laser Rifle, Sniper of Shotgun; eronder staat hoeveel je er nu van
kunt maken), in het midden een onderdeel: een rij per onderdeel, een kolom per materiaal. Een tegel met een groene rand
kun je nu maken, een donkere niet. Rechts staat wat het kost, met per materiaal wat je hebt en wat nodig is (groen is
genoeg, rood te weinig; met de muis erop zie je de naam, en of elke soort goed is, zoals bij glazen ruiten). **Make**
haalt het materiaal uit je inventaris (en je tweede hand) en geeft je het onderdeel. Scrollen op de lijst links gaat naar
het volgende wapen. De tafel onthoudt welk tabblad en wapen je het laatst open had. Geen twee recepten zijn hetzelfde.
De recepten staan in `src/main/resources/data/imttech/recipe` (type `imttech:gunsmithing`): een lijstje ingrediënten met
elk een aantal, dus met een datapack kun je ze veranderen.

**Patronen en de Reloading Bench.** Een **9mm Round** pers je op de **Reloading Bench** (ijzer, planken en een werkbank)
uit een **9mm Casing** (koper: 8 per staaf), een **9mm Bullet** (2 ijzerklompjes: 4 kogelpunten) en **Crushed
Gunpowder**: één per keer, shift-klik voor een stapel. Gewoon buskruit past daar niet: dat maal je eerst fijn in een
**Crusher** (op netstroom, 5 seconden per buskruit, zie "Barsten herstellen"). **1 buskruit = 10 Crushed Gunpowder**,
dus met één buskruit pers je 10 patronen. Het getal staat in de config: `[guns] crushedPerGunpowder`.
Bij elk schot springt de **huls** rechts uit het pistool en blijft hij liggen
(10 minuten); **rechtsklik op de grond** vlak bij de hulzen (met een lege hand of hulzen in je hand) raapt ze op, en
dan pers je er weer patronen van.

**Het magazijn, kogel per kogel.** Een **Glock 19 Magazine** (7 staal en Glock-veren, op de Gunsmith Table) houdt 15 patronen en stapelt niet: elk
magazijn heeft zijn eigen inhoud (het streepje). Houd het vast en druk **R**: elke druk duwt er één patroon uit je
inventaris in (inhouden gaat door), en **U** haalt er weer één uit (unload, ook inhouden). In het pistool zit er nog één in de **kamer** (15 + 1): heb je een magazijn van 5 en
herlaad je, dan heeft het magazijn er 4 en de kamer 1; een nieuw magazijn van 6 erin = 7 in totaal. **Sneak + R** met
het pistool steekt met de hand één patroon in de kamer, ook zonder magazijn.

**Herladen.** Met een **Magazine Pouch** om (zie hieronder) toont **R** de magazijnen in je pouch: klik er een (of druk
1-6, of nog eens R voor het volste) en het gaat erin; het oude magazijn komt op zijn plek in de pouch. Zonder pouch:
**R** gooit het magazijn uit het pistool (het komt in je inventaris), je scrolt naar een ander magazijn, **rechtsklik**
duwt het in het pistool, en als je het pistool weer pakt, laat je de slede los (de eerste patroon gaat in de kamer).
Dat duurt langer, en zo hoort het: een pouch is echt beter. **U** met het pistool is de **unload**: het magazijn eruit,
in je **inventaris** (sinds 28 november ook met een pouch om: in je pouch wissel je magazijnen met R, een unload haalt
het magazijn uit het spel; is je inventaris vol, dan valt het op de grond), en zonder magazijn trekt U de patroon uit
de kamer (die komt in je inventaris). Zit er nog een magazijn met patronen in, dan eerst dat eruit.

**De holster, de pouches en het wiel.** Een **Holster** (leer en een ijzerklompje) houdt één pistool, een **Grenade
Pouch** (leer en touw) vier stapels granaten, een **Magazine Pouch** (leer en een ijzerklompje) zes magazijnen of
cellen (`magPouchSize`, hoofdstuk 58; in twee rijen van drie). Je
draagt ze in de drie vakjes rechts van je poppetje in je inventaris (klik erin met het item aan je muis); zit
**Curios** in je modpack, dan zie je die vakjes niet en zitten ze in de Curios-slots "Holster" en "Pouch". Houd
**linker Alt** in: het wiel, een ring van tegels rond je muis (die in het midden begint). Elke soort heeft zijn vaste
plek: bovenaan je pistool, rechts je geweren op je slings, links elke granaatsoort, onderaan "wegsteken" (een pijltje
omlaag op wat je vasthoudt); rechts ernaast twee knoppen om een pouch te openen. Op een tegel staat alleen het
item, twee keer zo groot, met een getal (schoten, hoeveel granaten); wat het is en wat er gebeurt lees je in het midden
zodra je hem aanwijst. Schuif je muis naar een tegel en laat Alt los: gekozen (een tegel aanklikken kan ook; Esc of
rechtsklik annuleert). Het wiel staat er alleen zolang je Alt vasthoudt; laat je los zonder iets aan te wijzen, dan
gaat het dicht. Ondertussen **loop je gewoon door** (lopen, springen, sluipen, sprinten), zodat je dekking zoekt
terwijl je je wapen pakt; alleen de camera draait niet mee, want je muis kiest. Trekken: wat je
vasthield **valt op de grond** en het pistool (of de granaat) komt in dat vakje; het pistool trekken duurt even. Gooi je je laatste granaat van een soort, dan komt de volgende uit de pouch
vanzelf in je hand. "Put away" steekt weg wat je vasthoudt (het pistool in de holster, een granaat in de pouch, een
magazijn in de magazijnpouch). Een magazijn dat je met R uitwerpt, gaat in de magazijnpouch als daar plek is. Anderen
zien de holster met het pistool op je rechterheup, de granaatpouch links en de magazijnpouch achter, mét wat erin zit:
de granaten steken uit hun vakjes, de magazijnen staan rechtop in de hunne. **Een pouch vullen of leeghalen**: open hem
(uit het wiel, met een eigen toets uit Opties > Besturing, of rechtsklik met de pouch in je hand): een scherm met zijn
vakjes boven je inventaris; sleep of shift-klik magazijnen of granaten erin en eruit. Ga je dood zonder keepInventory,
dan vallen ze op de grond zoals de rest. **Ook de Remote EMP en de Remote Frag** gaan in de granaatpouch (sinds
1 december, jouw wens: "je moet remote bommen ook in je pouch kunnen steken"): ze staan in het wiel naast je granaten,
"Put away" steekt ze terug, en plak je de laatste uit je hand, dan komt de volgende uit de pouch. Een lading die nog
scherp van een muur kwam ("Live Remote Frag"), past er niet in, net als een scherpe granaat.

**Een keycard aan je nek** (sinds 12 november). Rechts naast het vakje van je rugzak zit het **nekvakje** (met Curios: het
slot "Necklace"): klik erin met een keycard aan je muis (van een stapel één), of kies "Put away" in het wiel met een
keycard in je hand. Anderen zien de kaart aan een koordje op je borst. In het wiel staat hij **rechtsboven**, tussen je
pistool en je slings (of op een eigen toets: "Quickdraw: keycard from your neck", standaard geen toets). Trekken werkt
anders dan bij een wapen: je hand hoeft niet leeg te zijn. Je houdt de kaart **over** wat je vasthield (dat valt niet en
schuift nergens heen), en zodra je hem tegen een keycardlezer houdt, hangt hij een halve seconde later weer aan je nek met
je eigen ding terug in je hand. Hij gaat ook terug als je een ander vakje van je werkbalk kiest, als je hem in het wiel
nog eens kiest of "Put away" kiest, als je iets anders trekt, en als je doodgaat (in je lichaam ligt hij op de plek van
je nek). Gooi je hem weg of raakt hij anders uit je hand, dan krijg je je eigen ding terug en blijft je nek leeg. Een
zakkenroller kan hem ook pakken (zie "Inbreken").

**Schieten.** Linkerklik = één schot (een Glock is semi-automatisch), rechterklik = richten over de korrel en de keep,
**H** = bekijken. De kogel vliegt echt (16 blokken per tick, dus niet meteen raak), zakt een heel klein beetje, doet
tot 24 blokken zijn volle schade (5, in het hoofd het dubbele) en op 80 blokken nog de helft, breekt glas (niet in een
beschermde zone, geen verstevigd glas), en een schildkoepel houdt hem tegen. Na het laatste schot met een leeg magazijn
blijft de slede open staan. Rechtsonder: de patronen in het magazijn, "+1" voor de kamer, hoeveel magazijnen en losse
patronen je bij je hebt, en wat er aan de hand is.

**Storingen en de tap-rack.** Soms blijft de huls klem zitten (half uit de uitwerpopening: "JAMMED") of gaat de patroon
niet af (een ketser: "MISFIRE"). Met nieuwe stalen onderdelen gebeurt dat zelden (0,4% en 0,15% per schot); met
versleten veren, slede, slagpin of trekker steeds vaker. **R** doet dan een **tap-rack**: een klap op het magazijn en
de slede naar achteren en naar voren; de klemzittende huls valt eruit (een ketser gaat verloren) en de volgende patroon
gaat erin.

**De skills.** Alles wat je met een pistool doet geeft ervaring (een schot 1, een treffer 2, iemand doodschieten 10,
herladen 3, een tap-rack 2, een patroon in een magazijn 1, trekken 1); elke keer dat de balk vol is krijg je een
**skillpunt** (het eerste bij 60, elk volgende 20% meer). Open de boom met **F6** (de toets "Gun skills" in Opties >
Besturing; niet via het wiel of het G-menu): links de **globale** skills (voor elk vuurwapen, 5% per niveau, een niveau kost het dubbele), rechts die van
de **Glock 19** zelf (8% per niveau); ze tellen bij elkaar op (tot 70% eraf). Reload (magazijnen, de slede, de
kamer), Recoil control (de terugslag), Steady aim (de spreiding), Quickdraw (trekken), Clearing (de tap-rack) en
Magazine handling (patronen in een magazijn); elk tot niveau 5, en elk volgend niveau kost een punt meer. Jouw keuze:
punten verdelen, zodat je kiest waar je goed in wordt. Wat je leert blijft na je dood. Alle getallen onder `[guns]`.

### De grote update 2.0: meer vuurwapens, te beginnen met de MP5
Jouw wens (hoofdstuk 103, 12 november): "meer guns, deze werken net zoals de Glock, de models zijn ook zoals de Glock":
de **MP5**, de **AK-47**, de **AWP** en de **Remington 870**, en attachments. Dit is de grote update, dus **versie 2.0**. De wapens
zijn er nu alle vier (de MP5, de AK-47, de AWP en de Remington 870), en de attachments ook: de Red Dot Sight, de
Sniper Scope, drie suppressors, twee grips, de tweepoot, de verlengbuis en de lange magazijnen. Alles wat bij "Vuurwapens: de Glock 19" staat (zes onderdelen die
slijten, storingen en de tap-rack, een patroon in de kamer, een magazijn dat je kogel per kogel vult, hulzen die eruit
springen, de magazijnpouch, de skills) geldt ook voor de nieuwe wapens. Dit is wat anders is.

**De MP5.** Een machinepistool, de H&K MP5A3 met uitgeschoven kolf, als echt 3D-model nagemeten van een foto (zoals de
Glock). Hij schiet dezelfde **9mm Round** als de Glock, maar heeft zijn eigen gebogen **MP5 Magazine** van **30**
patronen (30 + 1 met de kamer); een Glock-magazijn past er niet in. Een schot doet iets minder schade dan de Glock
(4,5), maar hij schiet veel sneller en preciezer, en heeft minder terugslag. In je hand houd je hem met je linkerhand
onder de handbeschermer; richten (rechtermuisknop) kijkt door de ring van het achterste vizier naar de ring met het
paaltje vooraan. Na een nieuw magazijn met een lege kamer trekt je linkerhand de **spanhendel** (links vooraan) naar
achteren en laat hem los.

**De keuzeschakelaar: toets X** (alleen met een vuurwapen in je hand; in Opties > Besturing > I.M.T heet hij "Fire
selector"). Elke druk zet de schakelaar een stand verder; rechtsonder bij je munitie zie je de stand, en de hendel klikt.
- **SAFE**: de trekker doet niets ("Safety on: press X").
- **SEMI**: één schot per klik. Zo staat een nieuw wapen.
- **BURST** (alleen de MP5): drie schoten per klik (`[guns] burstShots`).
- **AUTO**: houd de linkermuisknop in en hij blijft schieten, zo snel als het wapen kan (de MP5 tien schoten per
  seconde: `[guns] interval`).
De Glock heeft geen schakelaar: een echte Glock heeft geen veiligheidspal (X zegt dat dan).

**Zijn zes onderdelen** hebben dezelfde rollen als die van de Glock, met de namen van een MP5: de **Receiver** (de
behuizing met de kolf, de greep en de handbeschermer), de **Bolt Carrier** (met de spanhendel), de **Barrel**, de
**Recoil Spring**, de **Firing Pin** en de **Trigger Group**. Ze zijn van **staal** of **titanium** (polymeer blijft iets
van de Glock) en passen alleen in een MP5. Je maakt ze op de Gunsmith Table, tabblad "Make parts", onder **MP5**: in het
materiaal van het onderdeel Receiver 8, Bolt Carrier 6, Barrel 4, Recoil Spring 2 en 3 ijzerklompjes, Firing Pin 1 en 2
ijzerklompjes, Trigger Group 3; en bij elk onderdeel polymeer (4 voor de Receiver, 1 voor de rest): dat is het kenmerk
van de MP5, zo is geen recept hetzelfde als een ander. Het **MP5 Magazine**: 8 staal en een MP5 Recoil Spring.

**Bouwen op de Gunsmith Table.** Het frame dat je op de lege tafel sleept, zegt welk wapen het wordt: een MP5 Receiver
maakt een MP5. Een lang wapen zie je van opzij (scrollen draait het). De Recoil Spring en de Firing Pin zitten achter de
Bolt Carrier (eerst die eraf); de loop van een lang wapen steekt gewoon uit en kan er zo in of uit. Links staan nu ook
de onderdelen van de MP5 ("Bolt Carrier" met eronder "MP5, steel").

**Dragen: de sling.** Een lang wapen past niet in de holster. Sleep op de Gunsmith Table een **Gun Sling** op zijn plek
(onder het wapen); daarna past het wapen in een **sling-vakje** (op je rug of voor je borst, of het Curios-slot "sling")
en trek je het met het wiel (linker Alt), net als een lasergeweer. Zonder sling zegt het wiel "needs a sling". Een
wapen uit het creative-menu heeft zijn sling al. De sling eraf slepen geeft hem terug.

**De AK-47** (versie 2.1). Het aanvalsgeweer met de houten kolf, greep en handbeschermer, ook een echt 3D-model
nagemeten van een foto. Hij schiet zijn eigen patroon, de **7.62x39mm Round**, uit een gebogen **AK-47 Magazine** van
**30** (30 + 1 met de kamer). Een schot doet **9** schade (de MP5 4,5, de Glock 5), draagt verder (volle schade tot 50
blokken) en bewakers horen het van verder (72 blokken), maar hij schopt harder en schiet vanuit de heup minder precies.
Zijn schakelaar (X) heeft drie standen: **SEMI**, **AUTO** en **SAFE**; drie schoten per klik heeft hij niet. Je richt
door de keep van het achterste vizier (dat zit bij een AK ver naar voren, voor de kap) op de korrel tussen zijn twee
oren. De **spanhendel zit rechts** op de grendeldrager en beweegt bij elk schot mee; na een nieuw magazijn met een lege
kamer laat je rechterhand de greep even los en trekt ze de hendel naar achteren (je linkerhand houdt het wapen vast, en
het wapen kantelt een beetje zodat je de hendel ziet). Het magazijn kantelt schuin naar voren uit de behuizing. Zijn zes
onderdelen heten zoals bij de MP5 (Receiver, Bolt Carrier, Barrel, Recoil Spring, Firing Pin, Trigger Group), in
**staal** of **titanium**, en passen alleen in een AK-47. Je maakt ze onder **AK-47** op het tabblad "Make parts": dezelfde
aantallen staal of titanium als bij de MP5, maar met **planken** in plaats van polymeer (4 voor de Receiver, 1 voor de
rest; eender welk hout): hout is het kenmerk van de AK. Het **AK-47 Magazine**: 8 staal en een AK-47 Recoil Spring. Met
een Gun Sling eraan hangt hij op je rug of voor je borst, en op het Pegboard neemt hij 10 x 4 gaatjes in.

**De AWP** (versie 2.2). Het sluipschuttersgeweer uit Counter-Strike: de Arctic Warfare met de groene kunststof kolf met
het duimgat, ook nagemeten van een foto. Hij schiet **.338 Lapua Magnum** uit een recht magazijn van **5** (5 + 1 met de
kamer). Eén schot doet **30** schade (genoeg voor bijna alles zonder pantser), blijft dat doen tot 150 blokken en vliegt
tot 300; gericht is hij haarscherp, vanuit de heup juist het minst precies van allemaal. Bewakers horen hem van 96
blokken.
- **Het is een grendelgeweer: na elk schot druk je op R** (jouw keuze: "je moet na elk schot op R drukken om terug een
  round in de chamber te doen bij wapens die niet semi-auto zijn"). Na het schot blijft de lege huls in de kamer zitten:
  rechtsonder staat in het rood **PRESS R** en de trekker doet niets ("Spent casing in the chamber: press R"). R bedient
  de grendel: je rechterhand tilt de knop op, trekt de grendel naar achteren (pas nu springt de huls eruit), duwt hem
  weer naar voren (de volgende patroon gaat mee de kamer in) en drukt de knop omlaag. Dat duurt ruim een seconde
  (`[guns] cycleTicks`, 24 ticks). Is het magazijn leeg, dan werpt R alleen de huls uit.
- **R doet de rest zoals bij de Glock** zodra er een patroon in de kamer zit of er niets door te laden valt: het magazijn
  uitwerpen of wisselen uit je magazijnpouch. Een nieuw magazijn met een lege kamer: nog eens R (de grendel schuift de
  eerste patroon erin; niets gaat vanzelf). Sneak + R steekt een patroon met de hand in de kamer, U haalt hem eruit.
- **De schakelaar** (X) heeft twee standen: SEMI en SAFE.
- **Richten**: zolang er geen kijker op zit (zie "Attachments" hieronder), kijk je over een ijzeren vizier: de keep
  achteraan op de rail en de korrel vooraan op de loop, vlak achter de mondingsrem. Je kijkt daarbij over de kap van de
  grendel heen. Sinds 27 november is de keep dunner (twee smalle paaltjes; samen 1,0 pixel breed in plaats van 1,6, en
  lager): je oog zit bij de AWP dicht achter de keep, dus de oude bedekte je doel.
- **Zijn zes onderdelen**: Receiver (de kolf met de stalen behuizing en de rail), **Bolt** (de grendel met zijn knop),
  Barrel (de zware loop met de mondingsrem), **Mainspring** (de slagveer), Firing Pin en Trigger Group, in staal of
  titanium. Met een stalen Receiver is de kolf **groen**, met een van titanium **zandkleurig**. Je maakt ze onder **AWP**
  op "Make parts": Receiver 12 en **4 groene verf**, Bolt 8, Barrel 8 en 4 ijzerklompjes, Mainspring 2 en 3
  ijzerklompjes, Firing Pin 1 en 2 ijzerklompjes, Trigger Group 3 en 2 ijzerklompjes. Alleen de Receiver vraagt verf
  (jouw wens, hoofdstuk 139; eerst vroeg elk onderdeel groene verf). Het **AWP Magazine**: 5 staal en een AWP Mainspring.
- Met een Gun Sling eraan hangt hij op je rug of voor je borst (hij is lang: de loop steekt boven je hoofd uit); op het
  Pegboard neemt hij 12 x 3 gaatjes in, zijn magazijn 2 x 2.

**De Remington 870** (versie 2.3). Het pompgeweer (jouw keuze: "Remington 870, pomp"), de klassieke met de houten kolf
en het houten voorhout, ook nagemeten van een foto. Hij schiet **12 Gauge Shells**: elk schot is **acht korrels hagel**
(`[guns] pellets`) die een beetje uitwaaieren (`pelletSpread`, 4 graden). Elke korrel doet 3,5 schade: van dichtbij, als
ze allemaal raken, is dat 28 (bijna zoveel als de AWP); vanaf 10 blokken neemt het snel af en verder dan 40 blokken
vliegt de hagel niet. Bewakers horen hem van 80 blokken.
- **Geen magazijn, maar een buis.** De patronen zitten in de buis onder de loop: **6**, plus één in de kamer. Je laadt
  ze **één voor één met R**: het wapen kantelt op zijn kant en je linkerhand duwt een patroon door de laadopening
  onderaan. **Houd R ingedrukt** en hij blijft laden tot de buis vol is of je patronen op zijn (`loadShellTicks`, 9 ticks
  per patroon). Je kunt op elk moment bijvullen, ook met de buis half vol. **U** haalt er een patroon uit, terug in je
  inventaris (is de buis leeg, dan de patroon uit de kamer).
- **Het is een pomp: na elk schot druk je op R** (zoals de grendel van de AWP). Na het schot staat er in het rood
  **PRESS R** en doet de trekker niets; R trekt het voorhout naar achteren (de lege huls springt eruit) en duwt het weer
  naar voren (de volgende patroon gaat de kamer in). Dat is veel sneller dan een grendel: ruim een halve seconde
  (`cycleTicks`, 12 ticks). R kijkt eerst of er gepompt moet worden; hoeft dat niet, dan laadt R een patroon in de buis.
  Een lege 870 dus: R inhouden (zes patronen), loslaten, R (pompen: 5 + 1), en als je wil nog eens R (weer 6 + 1).
- **De schakelaar** (X): SEMI en SAFE. **Richten** doe je over de rug van de behuizing op de kraal (het koperen bolletje
  vooraan op de loop); gericht waaiert het schot iets minder uit.
- **Zijn zes onderdelen**: Receiver (de behuizing met de kolf en de buis), **Forend** (het voorhout dat je pompt, met de
  grendel eraan), Barrel, **Magazine Spring** (de veer in de buis), Firing Pin en Trigger Group, in staal of titanium. Je
  maakt ze onder **Remington 870** op "Make parts": Receiver 9, Forend 4, Barrel 6, Magazine Spring 2 en 4
  ijzerklompjes, Firing Pin 1 en 2 ijzerklompjes, Trigger Group 3; en bij elk onderdeel **stammen** (3 voor de Receiver,
  2 voor het Forend, 1 voor de rest; eender welk hout): dat is het kenmerk van de 870. Een magazijn maak je niet.
- Met een Gun Sling eraan hangt hij op je rug of voor je borst; op het Pegboard neemt hij 10 x 3 gaatjes in. In de
  skilltree (F6) staan de vuurwapens nu op de bovenste rij tabbladen en de lasergeweren eronder.

**Munitie per kaliber.** Elk kaliber heeft zijn eigen patroon, zijn eigen lege huls en zijn eigen kogelpunt, en ze
passen niet door elkaar: een AK-magazijn neemt alleen 7.62x39mm, een AWP-magazijn alleen .338 Lapua, een Glock- of
MP5-magazijn alleen 9mm, de buis van de 870 alleen 12 Gauge (heb je de verkeerde bij, dan zegt het spel "No 7.62x39mm
rounds in your inventory").
- **Maken** (zonder vorm, in de gewone crafting table): een **huls** van koperstaven (9mm: 1 staaf geeft er 8; 7.62x39mm:
  2 staven voor 8; .338 Lapua: 4 staven voor 8) en een **kogelpunt** van ijzerklompjes (9mm: 2 geven er 4; 7.62x39mm: 3
  voor 4; .338 Lapua: 4 voor 4). Voor de hagelpatroon: een **12 Gauge Hull** (de rode kunststof huls: 1 koperstaaf en 1
  polymeer geven er 8) en **12 Gauge Buckshot** (de hagel: 5 ijzerklompjes geven er 4).
- **De Reloading Bench perst elk kaliber.** De huls zegt welke patroon het wordt; de kogelpunt moet van hetzelfde kaliber
  zijn. Een 9mm-patroon kost één Crushed Gunpowder, een 7.62-patroon of een hagelpatroon **twee**, een .338-patroon
  **vier** (met 7 kruit pers je dus 3 patronen 7.62). Boven
  het vakje rechts staat welk kaliber er uitkomt. Past de kogelpunt niet bij de huls, dan staat er in het rood "The
  casing and the bullet are not the same caliber"; ligt er te weinig kruit voor één patroon, dan zegt de bank hoeveel er
  nodig is.
- **De hulzen** die uit de AK-47 springen zijn 7.62-hulzen: je raapt ze op als 7.62x39mm Casing, en de **dump pouch**
  houdt de twee soorten uit elkaar (elk in zijn eigen stapel).
- **De Ammo Box**: elk kaliber is zijn eigen soort (een doos 7.62 neemt geen 9mm). Houd je een magazijn tegen een doos,
  dan laadt het alleen als de patronen in de doos van zijn wapen zijn; anders zegt de doos wat erin zit.

**Attachments: de Red Dot Sight en de Sniper Scope** (versie 2.4). Jouw wens: "een attachment systeem, de attachments
maak je net zoals de gun parts in de Gunsmith Table". Een attachment is een item dat je op een vuurwapen zet; het slijt
niet. Een wapen heeft tot vier plekken, en op elke plek past er één: de **kijker** ("Sight"), de **loop** ("Muzzle": een
suppressor), **onder de loop** ("Underbarrel": een greep of de tweepoot) en bij de Remington 870 de **buis** ("Tube": de
verlengbuis). Eerst de kijkers; de rest staat eronder bij "Suppressors, grips, de tweepoot en de verlengbuis".
- **Maken**: op de Gunsmith Table, tabblad "Make parts", onderaan in de lijst links onder **Attachments**. De **Red Dot
  Sight** kost 2 staal, 1 glasplaat (een glass pane, eender welke kleur) en 2 redstone; de **Sniper Scope** 4 staal, 2
  amethistscherven en 2 glasplaten. In de crafting table kan het niet.
- **Erop en eraf: alleen op de Gunsmith Table** (jouw keuze). Leg het wapen op de tafel: boven het wapen staat een
  gestippeld vak "SIGHT". Sleep de kijker uit de lijst links op het wapen en hij klikt vast; in de lijst rechts staat
  dan bij Sight wat erop zit ("Red Dot" of "Scope 1-10x"). Eraf: sleep hem van het wapen, of klik op het kruisje. Er
  kan maar één kijker op: eerst de oude eraf. Je neemt het wapen mee met zijn kijker erop; in zijn tooltip staat dan
  "Sight: Sniper Scope".
- **Wat past waar**: de Red Dot Sight op elk vuurwapen (Glock 19, MP5, AK-47, AWP, Remington 870); de Sniper Scope op
  de MP5, de AK-47 en de AWP (voor een pistool is hij te groot, en op een hagelgeweer heb je er niets aan). Past iets
  niet op het wapen dat op de tafel ligt, dan staat er in de lijst links "does not fit". De tooltip van een attachment
  zegt ook waarop het past.
- **Een kijker staat op een onderdeel**: bij de lange wapens op de Receiver, bij de Glock op de **Slide** (hij schuift
  bij elk schot mee naar achteren). Zolang de kijker erop staat, krijg je dat onderdeel niet uit het wapen ("Take the
  Red Dot Sight off first"), en op een Glock zonder slede kan er geen kijker (de plek "SIGHT" is er dan niet).
- **De Red Dot Sight**: een klein open kijkertje met een rood stipje dat zelf licht geeft. Richt je (rechtermuisknop),
  dan komt het stipje in het midden van je beeld, in zijn raampje, en **je ziet je wapen gewoon nog** (jouw keuze:
  "zoals TACZ"). Je bent **sneller gericht** (1,4 keer: `[guns] redDotAimSpeed`) en een gericht schot is **preciezer**
  (de spreiding maal 0,7: `redDotAimSpread`). Vanuit de heup verandert er niets. Op de MP5 staat hij op een
  verhoginkje, zodat je over het vizier van de MP5 heen kijkt.
- **De Sniper Scope**: één kijker die van **1x tot 10x** gaat, en alles ertussenin (jouw keuze). Richt je, dan komt het
  oculair voor je oog: je kijkt door de ring met het dradenkruis, het hele beeld zoomt in, en onder de ring zie je je
  wapen nog (geen zwart beeld). **Scroll terwijl je richt** om in en uit te zoomen (elk tikje een vijfde verder of
  terug); rechtsonder staat de stand ("ZOOM 4.0x"), en de kijker onthoudt hem zolang het spel open is. Hoe verder je
  inzoomt, hoe trager je muis draait (10x ingezoomd = 10x trager), zodat je doel niet uit beeld schiet. Een gericht
  schot is nog preciezer (de spreiding maal 0,5: `scopeAimSpread`), maar de kijker is zwaar: je bent **trager gericht**
  (0,7 keer: `scopeAimSpeed`). Hoe ver hij hoogstens gaat: `scopeMaxZoom`. Bij de AWP laat je de kijker even los als je
  met R doorlaadt.
- **Het stipje en het dradenkruis staan precies in het midden van je beeld**, en blijven daar als je wapen een haar
  beweegt: daar gaat de kogel heen.
- **Je ziet de kijker overal**: op het wapen in je hand en in die van anderen, op je rug aan de sling, op het Pegboard,
  als item op de grond, en op het plaatje in je inventaris (zo zie je in je werkbalk welke AK-47 de kijker heeft).

**Suppressors, grips, de tweepoot en de verlengbuis** (versie 2.5). Zeven attachments erbij, voor de drie andere
plekken op een wapen. Je maakt ze ook onder **Attachments** op "Make parts" en zet ze er op de Gunsmith Table op en af.
- **Wat past waar.** De Glock: red dot en 9mm Suppressor. De MP5: alles voor 9mm (beide kijkers, de 9mm Suppressor, een
  van de twee grips). De AK-47: beide kijkers, de Rifle Suppressor, een van de twee grips. De AWP: beide kijkers, de
  Rifle Suppressor en de Bipod. De Remington 870: de red dot, de Shotgun Suppressor en de Tube Extension.
- **De suppressors** (dempers), één per soort kaliber: de **9mm Suppressor** (3 staal en 2 wol), de **Rifle Suppressor**
  (5 staal en 3 wol) en de **Shotgun Suppressor** (6 staal en 4 wol; een platte doos onder de vizierlijn, zodat je de
  kraal nog ziet). Met een demper is het schot een doffe plof: bewakers horen het nog maar van een kwart van de afstand
  (`[guns] suppressorNoise`), andere spelers tot 16 blokken (`suppressorHearing`) in plaats van 128, en er komt geen
  vlam uit de loop. De kogel doet een tikje minder schade (maal 0,9: `suppressorDamage`).
- **De Vertical Grip** (1 staal en 2 polymeer): een rechte greep onder de handbeschermer; je linkerhand houdt hem vast.
  **Minder terugslag** (maal 0,7: `verticalGripRecoil`).
- **De Angled Grip** (1 staal en 3 polymeer): een schuine greep. Je bent **sneller gericht** (1,3 keer:
  `angledGripAimSpeed`, bovenop een red dot) en je **trekt het wapen sneller** van je sling (1,3 keer:
  `angledGripDrawSpeed`). Onder een wapen zit de rechte greep of de schuine, niet allebei.
- **De Bipod** (4 staal en 4 ijzerklompjes), de tweepoot van de AWP (jouw keuze: "sneak je, dan staat hij op zijn
  pootjes"). De poten liggen naar voren onder de loop. **Sneak en sta stil** op de grond: ze klappen uit, rechtsonder
  staat **BIPOD DOWN**, en het wapen schopt bijna niet meer (de terugslag maal 0,15: `bipodRecoil`). Beweeg je of sta je
  op, dan klappen ze weer in. In je eigen beeld zie je de poten niet (ze zitten achter je wapen en je arm), daarom zegt
  de HUD het; anderen zien ze wel.
- **De Tube Extension** (4 staal en 2 ijzerklompjes), een verlengstuk op de buis van de Remington 870, met een klem aan
  de loop: **8 patronen** in de buis in plaats van 6 (`extendedCapacity`, het laatste getal). Haal je hem er op de
  tafel af terwijl er meer dan 6 in zitten, dan krijg je de patronen die niet meer passen terug.
- **Op de Gunsmith Table.** De plekken voor attachments staan er zodra het wapen compleet is: "SIGHT" boven het wapen,
  "MUZZLE" voor de loop, "UNDERBARREL" onder de handbeschermer, "TUBE" onder de loop van de 870. Rechts staat bij elke
  plek wat erop zit. Een attachment houdt het onderdeel vast waar het op staat: de demper de Barrel, een greep, de
  tweepoot en de verlengbuis de Receiver, de kijker de Receiver (bij de Glock de Slide). In de lijst links staat bij een
  demper voor welk kaliber hij is ("9mm, muzzle") en bij alles of het past.
- **De tafel is groter** (de Gunsmith Table en de Laser Workbench): 40 pixels breder en 28 hoger, zodat een wapen met een
  demper erop in beeld past en alle regels rechts boven de knop.

**De lange magazijnen (extended mags)** (versie 2.6). Jouw keuze: "een eigen groter magazijn". Elk wapen met een
magazijn heeft er een tweede, langer magazijn bij, als eigen item: het **Glock 19 Extended Magazine** (33 patronen in
plaats van 15), het **MP5 Extended Magazine** (40 in plaats van 30), het **AK-47 Extended Magazine** (40 in plaats van
30) en het **AWP Extended Magazine** (10 in plaats van 5). De getallen staan in `[guns] extendedCapacity`.
- **Maken**: op de Gunsmith Table, "Make parts", onder het wapen, op de rij **Extended Magazine** (onder "Magazine").
  Het kost 4 staal meer dan het gewone magazijn en dezelfde veer: Glock 11 staal en Steel Springs, MP5 12 staal en een
  MP5 Recoil Spring, AK-47 12 staal en een AK-47 Recoil Spring, AWP 9 staal en een AWP Mainspring.
- **Het werkt zoals het gewone magazijn**: vullen met R (inhouden), rechtsklik om het in het wapen te steken, R op het
  wapen om het uit te werpen of te wisselen uit je magazijnpouch. Het past alleen in zijn eigen wapen. In het wapen
  staat rechtsonder dan bijvoorbeeld 40 + 1.
- **Je ziet het**: het magazijn steekt verder onder het wapen uit (bij de Glock ver onder de greep), in je eigen beeld,
  bij anderen, op je rug, op de Gunsmith Table, als item op de grond en op het plaatje in je inventaris. In je hand en
  in de magazijnpouch is het een derde langer dan een gewoon magazijn; op het Pegboard neemt het 2 x 5 gaatjes in (dat
  van de AWP 2 x 3). Bij de AWP is het lange magazijn op het plaatje in je inventaris (en in een item frame) even breed
  als het gewone: het plaatje is daarvoor in de hoogte samengedrukt. Je herkent het aan zijn naam, aan de 10 in de
  tooltip en aan de langere ribbels.
- **Het wapen als item** (in je inventaris, op de grond, in een item frame, in andermans hand) is nu getekend uit zijn
  onderdelen, zoals op je rug en op het Pegboard: je ziet het materiaal van elk onderdeel, welk magazijn erin zit (of
  dat er geen in zit), de sling en de attachments.

**Attachments op de lasergeweren** (versie 2.7). Jouw keuze: "red dot, sniperkijker en grips" ook op de lasergeweren
(geen demper en geen lang magazijn). Het zijn dezelfde items; je zet ze er op de **Laser Workbench** op en af, zoals op
de Gunsmith Table (maken doe je ze op de Gunsmith Table).
- **Wat past waar** (sinds hoofdstuk 161): de **Red Dot Sight**, de **Sniper Scope**, de **Vertical Grip**, de **Angled
  Grip** en de **Bipod** passen op alle vier (Laser Pistol, Rifle, Sniper en Shotgun), en ook de **demper** (op de loop: stiller
  schot, geen lichtflits) en de **Tube Extension** (alleen als model: een lasergeweer heeft geen buismagazijn). Een lasergeweer heeft bij het maken nooit een attachment.
- **Een kijker komt in de plaats van het eigen vizier** van het geweer: het gouden raampje van de rifle, de vizierrail
  van de shotgun, de kijker van de sniper. Het onderdeel Optics blijft in het geweer zitten en telt gewoon mee; je ziet
  alleen zijn behuizing niet meer. Haal je de kijker eraf, dan staat het eigen vizier er weer.
- **De Laser Sniper met de Sniper Scope**: je kijkt nu door de kijker zoals bij de AWP: de ring met het dradenkruis, het
  hele beeld zoomt in van **1x tot 10x** (scrollen terwijl je richt; rechtsonder "ZOOM 4.0x"), en je ziet je geweer nog
  (jouw keuze: "geen zwart beeld"). Zonder Sniper Scope heeft de Laser Sniper alleen zijn gewone vizier: geen inzoomen en geen zwart
  beeld (sinds hoofdstuk 161). Met een Red Dot Sight erop zoomt hij maar een beetje (zijn eigen kijker zit er dan niet op).
- **Wat ze doen** is hetzelfde als op een vuurwapen: de red dot sneller en preciezer richten, de kijker preciezer maar
  trager, de rechte greep minder terugslag, de schuine greep sneller richten en trekken (dezelfde getallen onder
  `[guns]`).
- **Op de Laser Workbench** staan de plekken "SIGHT" (boven het geweer) en "UNDERBARREL" (onder de loop) zodra het geweer
  compleet is; rechts staat wat erop zit. Je ziet de kijker en de greep ook op het geweer in je hand, bij anderen, op je
  rug, op het Pegboard en op het plaatje in je inventaris (ook een lasergeweer is als item nu getekend uit zijn
  onderdelen).

**DLA-soldaten met de nieuwe wapens, en attachments in buit** (versie 2.8). Jouw keuzes: "DLA-soldaten met de
nieuwe wapens" en "attachments in buit".
- **Wat een soldaat draagt**: niet meer alleen een Glock 19 of een lasergeweer. Van elke honderd soldaten dragen er
  ongeveer 20 een **Glock 19**, 16 een **MP5**, 16 een **AK-47**, 6 een **AWP**, 7 een **Remington 870**, 22 een
  Laser Rifle en 13 een Laser Pistol. Dat geldt overal waar soldaten staan: de bunker, het versterkingsteam bij een
  alarm en de toren.
- **Elk wapen vecht anders**:
  - de **Glock 19**: losse schoten, zoals altijd (4 schade, dat is 2 hartjes);
  - de **MP5**: een **salvo van drie** kleine kogels (elk 2 schade);
  - de **AK-47**: een **salvo van twee** zwaardere kogels (elk 3,5), van iets verder (22 blokken in plaats van 18);
  - de **AWP**: een **sluipschutter**. Hij schiet tot **40 blokken** ver en veel preciezer (er zit altijd een Sniper
    Scope op), en een treffer doet 9 schade. Daar staat tegenover: hij moet je eerst **een seconde zien** voor hij
    schiet (duik weg en hij begint opnieuw), hij laadt na elk schot door (je hoort de grendel) en er zitten vier
    seconden tussen twee schoten. Kom je dichtbij, dan loopt hij achteruit;
  - de **Remington 870**: **acht korrels hagel** per schot (elk 1,2 schade): van dichtbij gevaarlijk, van ver bijna
    niets. Hij schiet pas vanaf 12 blokken, dus hij komt naar je toe, en na elk schot hoor je hem pompen.
- **Wat erop zit**: bij ongeveer drie op de tien vuurwapens zit er een attachment op: meestal een Red Dot Sight,
  soms een greep (MP5, AK-47), de tweepoot (AWP), de verlengbuis (870) of een demper (nooit op de AWP: een schot van
  40 blokken ver dat je niet hoort, is niet eerlijk). Het werkt ook voor hem: met een kijker schiet hij preciezer,
  met een demper is zijn schot een doffe plof en doet zijn kogel een tikje minder schade.
- **In rust** draagt een soldaat een lang wapen met twee handen voor zijn lijf, de loop schuin naar de grond; ziet
  hij je, dan gaat het wapen omhoog. Een Glock hangt gewoon in zijn hand.
- **Buit**:
  - laat hij zijn wapen vallen (8 op de 100), dan zit alles wat erop zat er nog op, en het is geladen;
  - in zijn **rugzak** (als hij er een droeg) zit munitie voor **zijn** wapen (9mm, 7.62, .338 of hagelpatronen), soms
    een magazijn of een onderdeel van zijn wapen, en bij ongeveer een op de zeven een los attachment;
  - een soldaat die door een speler valt, laat 5 op de 100 keer een los attachment vallen;
  - in de **kisten**: de slaapzaal van de bunker (3 op de 10 kisten: een Red Dot Sight, een greep of een 9mm
    Suppressor), de voorraadtonnen van de bunker (2 op de 3: munitie voor de vier kalibers), de kluis van de bunker (2
    op de 3: de Sniper Scope, de Rifle of Shotgun Suppressor, de Bipod, de Tube Extension of een leeg Extended
    Magazine), de kisten van de toren (3 op de 10) en de kluis van de toren (2 op de 3: de Sniper Scope, een Red Dot
    Sight, een demper of de Bipod).
- **De getallen** staan onder `[dla]`: `weaponWeights` (hoe vaak hij welk wapen draagt: zet een getal op 0 en dat
  wapen komt niet meer voor), en per vuurwapen `gunDamage`, `gunBurst`, `gunInterval`, `gunRange` en `gunSpread`;
  verder `attachmentChance` (iets op zijn wapen) en `packAttachmentChance` (iets in zijn rugzak). De oude getallen
  `laserDamage`, `spread`, `fireInterval` en `attackRange` gelden nu alleen nog voor zijn lasergeweren.

**How it works en de showcase** (versie 2.9). De nieuwe wapens en de attachments hebben hun eigen uitleg: houd **W**
op het item in je inventaris (of klik op het **?** boven je craftraster: de wapens staan bij Weapons, de attachments
bij Attachments).
- **MP5 and AK-47** (op de MP5, de AK-47, hun magazijnen en de 7.62-patroon): het wapen groot in beeld, een salvo, de
  keuzeschakelaar met X (met een plaatje van je HUD) en de drie standen na elkaar, de spanhendel, de sling en de zes
  onderdelen.
- **AWP** (op de AWP, zijn magazijnen en de .338-patroon): één schot van ver, PRESS R en de grendel (met een plaatje van
  je HUD), het beeld door de Sniper Scope, de tweepoot van opzij (sneaken en stilstaan) en de onderdelen.
- **Remington 870** (op de 870 en de hagelpatroon): hagel die uitwaaiert, pompen na elk schot, de buis die je patroon
  per patroon laadt, de verlengbuis en de onderdelen.
- **Attachments** (op elk attachment en elk lang magazijn), twee animaties (blader met de pijltjes bovenaan): eerst
  wat het zijn, erop en eraf op de Gunsmith Table (een plaatje van de tafel met een AWP) en de kijkers (het beeld door
  de red dot en door de kijker); dan de dempers (een luid en een gedempt schot), de grips, de tweepoot en de
  verlengbuis, de lange magazijnen, de lasergeweren, en waar je ze vindt.
- De uitleg van de **Gunsmith Table**, de **Laser Workbench** en de **Glock 19** heeft nieuwe plaatjes: de tafel is
  groter en maakt nu ook attachments, en de skilltree heeft twee rijen wapens.
- **De showcase** (`python tools/showcase.py`) heeft zes nieuwe onderdelen, onder "De grote update": de MP5 en de
  AK-47 (de schakelaar, het lange magazijn), de AWP (de grendel, de kijker, de tweepoot), de Remington 870 (de pomp en
  de buis), de attachments (op de Gunsmith Table en op vijf wapens), de attachments op de lasergeweren, en de
  DLA-soldaten met de nieuwe wapens.
- Ook beter: op de Laser Workbench liep "Netherite" rechts een pixel onder het kruisje door; nu past het.

**De getallen** staan in `config/imttech.toml` onder `[guns]`: elk rijtje heeft nu vijf getallen, in de volgorde Glock
19, MP5, AK-47, AWP, Remington 870 (schade, tempo, bereik, kogelsnelheid, magazijn, het lange magazijn, spreiding,
terugslag, korrels per schot, hoe lang doorladen duurt, hoe ver bewakers het horen). Had je al een configbestand, dan
krijgen die rijtjes hun nieuwe standaardwaarden.

**Voor wie de modellen wil aanpassen.** Elk wapen heeft zijn eigen bestand (`tools/mp5_model.py`,
`tools/ak47_model.py`, `tools/awp_model.py`, `tools/r870_model.py`), gebouwd met `tools/longgun.py` en
`tools/gunmesh.py`; `python tools/generate_gun_models.py mp5` (of `ak_47`, `awp`, `remington_870`) schrijft alleen dat
wapen opnieuw, en met `--assets <map>`
naar een proefmap die je met `tools/preview_obj.py --assets <map>` bekijkt. De omtrek van een foto halen doet
`tools/trace_outline.py` (met `--colour r,g,b` alleen wat een bepaalde kleur heeft, zoals de kolf van de AWP naast zijn
zwarte kijker). De patroon, de huls en de kogelpunt van een nieuw kaliber staan in `tools/ammo_models.py`
(`python tools/generate_gun_models.py 762 338 12g`), de attachments in `tools/attachment_models.py`
(`python tools/generate_gun_models.py red_dot_sight sniper_scope suppressor_9mm vertical_grip bipod ...`). De geluiden:
`py -3.12 tools/generate_sounds.py mp5_fire mp5_charge ak47_fire ak47_charge awp_fire awp_bolt shotgun_fire shotgun_pump ...`.

### Lasergeweren uit onderdelen: de Laser Workbench, de Nether Star, de slings
Jouw wens (hoofdstuk 55): de lasergeweren horen in hetzelfde systeem als de Glock: uit onderdelen gebouwd op een nieuwe
tafel, heel duur (endgame), met slijtage maar zonder storingen; het laserpistool in de holster, de andere geweren aan een
sling op je rug of voor je borst, te trekken met het wiel, en de skills voor alle vijf de wapens. De getallen staan onder
`[guns]` (de slijtage en het trekken) en `[weapons]` (de geweren zelf).

**Zes onderdelen, twee kwaliteiten.** Elk lasergeweer bestaat uit een **frame** (de onderkant van de romp, de kolf en de
greep: hoe snel je trekt), een **receiver** (het bovenstuk met de slede, de spanhendel, de grendel of de pomp: de terugslag
en het herladen), een **emitter** (de loop met de lens: de schade en het bereik), de **optics** (het vizier of de kijker: de
spreiding), een **capacitor** (het gloeiende blokje rechts opzij: hoeveel lading een schot kost) en een **trigger module**
(hoe snel je schiet). Een onderdeel hoort bij één geweer (een emitter van een rifle past niet op een sniper) en bestaat in
**titanium** (de getallen uit de config gelden voor titanium) of **netherite** (donker paarsbruin metaal; iets meer schade,
minder terugslag, en het slijt het minst). Je maakt ze op de **Gunsmith Table** (tabblad "Make parts", zie de Glock
hierboven), niet in de crafting table. Titanium onderdelen kosten titaniumstaven met diamanten, Computer Chips, een Laser
Module (de emitter) of een Laser Cannon Capacitor met een redstoneblok (de capacitor), en voor de kijker van de sniper een
verrekijker. Het pistool is het goedkoopst (frame 4 titanium en een chip, receiver 3 titanium en een diamant, emitter 2
titanium, een Laser Module en een glazen ruit, optics 2 titanium, een ruit en een diamant, capacitor 1 titanium, een
Laser Cannon Capacitor, een diamant en een redstoneblok, trigger 1 titanium, een chip en redstone). De rifle, de sniper en
de shotgun kosten meer (frame 7 titanium en een chip, receiver 5 titanium en een diamant, emitter 3 titanium, een Laser
Module, een ruit en een diamant, capacitor 2 titanium, de capacitor, 2 diamanten en een redstoneblok, trigger 2 titanium,
een chip en redstone; optics: de rifle 2 titanium, 2 diamanten, een ruit en een chip, de sniper hetzelfde met een
verrekijker in plaats van de chip, de shotgun 2 titanium, een diamant en een ruit), en elk onderdeel heeft het kenmerk
van zijn geweer erbij: **2 Nether Quartz** (rifle), **2 Amethyst Shards** (sniper) of **2 Glowstone Dust** (shotgun).
Zo is geen recept hetzelfde. Een netherite onderdeel is datzelfde titanium onderdeel plus **twee Netherite Ingots** (ook
een gebruikt onderdeel mag: het wordt weer nieuw; heb je er meer, dan gaat het meest versleten weg). De oude recepten
van de geweren zelf zijn weg: die bouw je nu op de tafel.

**De kern en de sling.** In elk geweer hoort een **Nether Star** (de kern): zonder kern schiet het niet ("NO NETHER STAR -
LASER WORKBENCH"). Je steekt hem op de werkbank in het vak "core" (achter in de romp zie je hem gloeien) en haalt hem er
ook weer uit, bijvoorbeeld om hem in een ander geweer te zetten. Een **Gun Sling** (3 leer en 2 touw, op de Gunsmith
Table) hang je op de
werkbank aan een rifle, sniper of shotgun (een pistool heeft er geen vak voor); met een sling past het geweer in een
sling-vakje (hieronder) en zie je de leren band langs de rechterkant van het geweer.

**De Laser Workbench** (titanium, een Laser Module, staal en een Gunsmith Table). Werkt precies zoals de Gunsmith Table:
links de laseronderdelen, Nether Stars, slings en lasergeweren uit je inventaris, in het midden het geweer groot op de tafel
(scrollen draait, rechts slepen kantelt; een sniper staat kleiner, hij is lang). Begin met een **frame** (dat zegt welk
geweer het wordt), sleep de rest naar zijn plek: wat ontbreekt staat gestippeld ernaast. Rechts zie je per onderdeel zijn
kwaliteit en conditie, en "in" bij de kern en de sling. Een onderdeel eraf slepen (of [x]) geeft het terug met zijn
conditie; de kern komt terug als Nether Star, de sling als Gun Sling; het frame kan er pas als laatste uit, en dan is het
geweer weg en krijg je de cel terug. "Take the gun" neemt het mee. Een geweer uit een oude wereld (van voor dit hoofdstuk)
krijgt vanzelf complete titanium onderdelen en een kern zodra het in je inventaris ligt; de geweren van DLA-soldaten
hebben wel onderdelen maar **geen** Nether Star (die haal je niet bij een soldaat).

**Slijtage, zonder storingen.** Elk schot heeft per onderdeel een kans om een punt te slijten: de helft van de Glock
(`laserWearFactor` 0,5), dus titanium 0,4% en netherite 0,15% per schot. Een laser heeft geen hulzen, dus geen storingen:
onder 40% maakt een versleten onderdeel zijn eigen cijfer slechter (tot 50% vlak voor het kapot is, `laserWornPenalty`): de
emitter doet minder schade en reikt minder ver, de optics strooien meer, de capacitor kost meer lading per schot, de
trigger schiet trager, de receiver geeft meer terugslag en herlaadt trager, het frame trekt trager. Op 0% is het kapot en
doet het geweer niets ("EMITTER BROKEN - LASER WORKBENCH") tot je het vervangt. In de tooltip van het geweer, in je
eigen beeld (je ziet alleen wat erin zit) en op de tafel zie je elk onderdeel.

**Het laserpistool in de holster, de andere geweren aan je sling.** De **Holster** neemt nu ook het Laser Pistol (één pistool
tegelijk: de Glock óf het laserpistool). Naast je harnas heb je twee **sling-vakjes**: in je inventaris staan ze onder het
2x2-craftraster, rechts van het vakje van je andere hand (met Curios: het slot "Sling", twee vakjes); daar gaat een rifle,
sniper of shotgun **met een sling** in, het geweer zelf (zonder sling past het niet). Het eerste vakje hangt het geweer
schuin over je **rug**, het tweede voor je **borst**, allebei met een leren band over je schouder; anderen zien het,
jijzelf met F5. In het **wiel** (linker Alt) staan ze rechts, met hun schoten erop; wijs je er een aan, dan zegt het midden
"Laser Rifle, on your back, 23 shots". Trekken van je
sling duurt langer dan uit de holster (`slingDrawTicks` 18 tegen `drawTicks` 12), en de skill Quickdraw helpt ook hier.
**Wisselen** (jouw keuze): wat je vasthoudt als je trekt gaat in zijn eigen plek in plaats van op de grond, als dat kan:
een pistool in de holster, een geweer met sling in een vrij sling-vakje (dat van het geweer dat je net trekt is net
vrijgekomen), een granaat in de pouch, een magazijn of cel in de magazijnpouch; past het nergens, dan valt het. Heb je
dus je Glock vast en pak je je laser rifle, dan holster je de Glock; pak je daarna de Glock weer, dan gaat de rifle terug
op je rug. "Put away" hangt een geweer met sling op je rug. Er zijn eigen toetsen voor (Opties > Besturing: "Quickdraw:
gun on your back" en "... on your chest", standaard geen toets).

**Cellen in de magazijnpouch.** De **Magazine Pouch** neemt ook energiecellen (ze staan rechtop in de vakjes, naast de
magazijnen). R met een lasergeweer en een vollere cel in je pouch toont de cellen (met hoe vol): klik er een (of 1-6, of
nog eens R voor de volste), en de oude cel komt op zijn plek in de pouch. Zonder vollere cel in je pouch haalt R de cel
eruit (hoofdstuk 57: zoals de Glock; een cel erin gaat met rechtsklik met de cel in je hand, en U haalt hem eruit; de
tijden: `gunEjectPart` en `gunInsertPart` van de herlaadtijd). Rechtsonder telt "Cells" de cellen in je inventaris én in
je pouch.

**De skills voor alle vijf.** In de skilltree (F6) kies je rechts bovenaan het wapen: Glock 19, Pistol,
Rifle, Sniper of Shotgun (het begint op wat je vasthoudt); elk lasergeweer heeft zijn eigen rij naast de globale skills, en
ze tellen op. Reload maakt het wisselen van een cel korter, Recoil control de terugslag kleiner, Steady aim de spreiding
(ook het kruisje), Quickdraw het trekken uit de holster of van je sling. Clearing en Magazine handling zijn er alleen voor
de Glock (een laser heeft geen storingen en geen magazijn). Schieten, raken, iemand doodschieten met een laser, een cel
wisselen en trekken geven ervaring, net als bij de Glock.

### De armory: het Pegboard en de Ammo Box
Jouw wens (hoofdstuk 67): al je wapens mooi aan de muur hangen, en munitiekisten waar je zonder scherm munitie in en uit
klikt. De getallen staan onder `[armory]`.

**Het Pegboard** (4 per recept: 4 stalen staven en 5 ijzerklompjes, om en om). Een dun stalen paneel met gaatjes: zet het
tegen een muur (klik je op de vloer, dan kijkt het naar jou). Panelen naast en boven elkaar worden **één wand**. Elk paneel
heeft 8 x 8 gaatjes, en alles klikt vast op dat raster.
- **Rechtsklik met een wapen**: het hangt waar je klikt, met zijn midden op je klik; past het daar niet, dan op het
  dichtstbijzijnde vrije plekje (tot 2 gaatjes ernaast), anders "No room here". Houd je iets vast dat erop mag en kijk je
  naar een paneel, dan zie je een **blauw kader** waar het komt (rood: geen plek).
- Wat erop mag: de **Glock 19** en de vier **lasergeweren** (met alles erin: onderdelen, slijtage, magazijn of cel, de
  Nether Star en de sling; je ziet ze ook zo hangen), **magazijnen** en **energiecellen**, alle **granaten**, de Remote EMP
  en Remote Frag met hun **triggers**, de **holster**, de **pouches**, de **Gun Sling** en de **Ion Blaster**.
- Hoe groot (in gaatjes): sniper 10 x 3, rifle 8 x 3, shotgun 7 x 3, laserpistool en Ion Blaster 4 x 4, Glock 4 x 3,
  magazijn en cel 1 x 3, trigger 1 x 4, granaat, Remote EMP/Frag en pouch 2 x 2, holster 2 x 3, sling 3 x 3. Een sniper
  past dus niet op één paneel, wel over twee naast elkaar: een wapen mag over de panelen rechts en boven hangen.
- Sinds hoofdstuk 72 ook de **rugzakken** (met de banden naar je toe en hun MOLLE-pouches erop; wat erin zit blijft
  erin): Assault Pack 5 x 6, Patrol Pack 6 x 7, Rucksack 7 x 9; en de losse **MOLLE-pouches** 3 x 3.
- **Rechtsklik met een lege hand** op wat hangt: je pakt het (in je hand), precies zoals het was. Je ziet een **wit
  kader** om wat je zou pakken.
- **Sneak + rechtsklik met een lege hand**: het draait: loop naar links (je ziet de linkerkant), naar rechts, naar beneden,
  naar boven. Een stand die niet past wordt overgeslagen (een sniper op één rij panelen gaat dus van links naar rechts en
  weer terug).
- **Iedereen** mag eraan (jouw keuze, zoals een item frame), maar alleen **van dichtbij** (hoofdstuk 71): je staat
  hooguit 2 blokken voor het bord (het punt waar je klikt ligt hooguit 3 blokken van je ogen, `pegboardReach`). Van
  verder weg zie je geen kader en zegt een klik "Too far away". Breek je een paneel af, dan valt wat erop hing eraf, ook
  wat van een paneel ernaast over dit paneel hing.
- **Vastzetten** (hoofdstuk 70 en 71): **sneak + linksklik** op wat hangt zet het vast: zijn **omtrek** wordt grijs op het
  paneel geverfd: een dun lijntje eromheen, net iets lichter dan het bord (hoofdstuk 95). Nog eens sneak + linksklik
  zet het weer los. Op een lege plek, of zonder sneak, breekt linksklik gewoon het paneel. Pak je een vastgezet item,
  dan blijft dat lijntje op de plek (de **schaduw**, niet opgevuld). Daar kan alleen **hetzelfde soort** op: elke
  Glock op een Glock-plek, elk Glock-magazijn op een
  magazijnplek, elke Laser Rifle op een rifle-plek. **Rechtsklik op de schaduw** met zo'n item en het hangt er weer,
  precies zoals het hing (ook gedraaid), en weer vastgezet. Sneak + linksklik op een schaduw veegt hem weg. Een schaduw
  is geen echt item: breek je het paneel af, dan valt hij niet op de grond.
  Sinds hoofdstuk 156 rekent je spel de vorm van elk wapen één keer uit en tekent het daarna alleen een lintje langs de
  rand (eerst werd elk wapen voor zijn omtrek negen keer per beeld getekend: dat gaf lag in een armory). Een wapen dat je
  net ophangt, krijgt zijn omtrek daarom een fractie van een seconde later. Op een camerabeeld zie je de omtrek niet.
- **Elke soort granaat** heeft zijn eigen kleur omtrek, zodat je ziet wat waar hoort: EMP roodachtig, frag groen,
  smokebom donkerder grijs (een gekleurde smokebom een beetje in zijn rookkleur), flashbang het lichtst. De sticky's,
  Remote EMP/Frag en hun triggers krijgen de kleur van hun soort (en ze hebben elk een andere vorm). De rest is grijs.
- **Een hoek** (hoofdstuk 70): in een binnenhoek **rechtsklik je met een Pegboard op de andere muur**: het tweede paneel
  komt in hetzelfde blok. Elke muur heeft zijn eigen gaatjes. Het gaatje direct naast de andere muur blijft vrij (daar zit
  dat paneel), en de twee gaatjes daarna mogen alleen vol als op de andere muur op die hoogte niets in de hoek hangt (anders
  steken ze door elkaar). Hangt er al iets in dat eerste gaatje, dan zegt hij "Take down what hangs in the corner first".
  Breek je een hoek af, dan krijg je twee Pegboards terug.

**De Ammo Box** (2 ijzer, een hendel en 5 stalen staven). Een olijfgroene munitiekist op de grond. **Eén soort per kist**:
9mm-patronen, hulzen, kogelpunten, Glock-magazijnen of energiecellen; wat je er als eerste in doet, bepaalt de soort, en is
hij weer leeg, dan mag er iets anders in. Op het **etiket** staan een plaatje en het aantal (rood als hij vol is). Er passen
1024 losse patronen, hulzen of kogelpunten in (`ammoBoxLoose`) of 12 magazijnen of cellen (`ammoBoxPieces`).
- **Rechtsklik met spullen**: de stapel in je hand erin. **Sneak + rechtsklik**: alles van die soort uit je inventaris.
- **Rechtsklik met een lege hand**: een stapel eruit (of één magazijn of cel: de volste). **Sneak + rechtsklik**: er één
  uit. Het komt in je inventaris, niet in je hand, zodat je kunt blijven klikken (anders stopte de volgende klik het er
  meteen weer in).
- **Een magazijn laden**: houd **rechtsklik ingedrukt** met een magazijn op een kist patronen: patroon na patroon, net zo
  snel als met R (dezelfde animatie en ervaring). De HUD zegt "Hold right-click: 237 in box". Met **sneak** gaan ze er
  patroon na patroon uit, terug in de kist.
- **Wisselen**: een **lasergeweer** op een kist cellen: je cel gaat erin en de volste cel komt in je geweer (zo lang als
  herladen uit je pouch). Een **Glock** op een kist magazijnen doet hetzelfde met je magazijn. Ligt er niets voller in,
  dan "No fuller cell in this box".
- Een magazijn of cel op een **lege** kist gaat er zelf in (dan wordt het een kist magazijnen of cellen).
- **Afbreken**: alles blijft erin, zoals een shulkerdoos; de tooltip zegt wat erin zit ("240 9mm Round inside (1024 max)",
  bij magazijnen hoeveel patronen erin zitten, bij cellen hoe vol ze gemiddeld zijn). Lege kisten stapelen weer.

### Militaire rugzakken
Jouw wens (hoofdstuk 72): rugzakken zoals Sophisticated Backpacks, maar minder OP en militair. De getallen staan onder
`[backpacks]`.

**Drie maten.** Elk heeft MOLLE-banden op de voorkant (rijen band om pouches aan te hangen, zie stap 2 in PLAN.md), een
klep, een handvat, schouderbanden en zwarte gespen.
- **Assault Pack**: klein, **18 vakjes**. Recept: 6 leer, een touw, een kist en een ijzerstaaf.
- **Patrol Pack**: **27 vakjes** (zo groot als een kist), met twee zijzakken. Recept: 2 polymeer, 3 leer, een touw, een
  kist en 2 stalen staven.
- **Rucksack**: **36 vakjes**, op een titanium frame, met een slaapmat bovenop en een heupband. Recept: 2 titanium, 2
  polymeer, 2 stalen staven, een touw, een kist en een leer.

**Dragen.** In het vakje **Back** in je inventaris (rechts naast de twee sling-vakjes; met Curios het slot "back"). Je ziet
hem op je rug, de banden over je borst. Een geweer op je rug (sling) hangt over de rugzak heen.

**Openen kost tijd** (jouw keuze): eerst rits je hem open, **anderhalve seconde stilstaan** (`zipSeconds`), met een balkje
onder je vizier; beweeg je, dan stopt de rits ("Hold still to unzip the backpack"). Daarna staat zijn scherm open, met een
**sorteerknop** (SORT: gelijke stapels samen, alles op een rij). Met de rugzak open **loop je traag** door (40 % van je
snelheid, `openWalkSpeed`): W, A, S en D werken, springen en sprinten niet (Shift heb je nodig voor shift-klikken).
- **Op je rug**: de rugzaktoets, standaard **B**, of de knop **Backpack** in het
  wiel (linker Alt).
- **In je hand**: rechtsklik. Het vakje met de open rugzak zit dan op slot.
- **Neerzetten**: **sneak + rechtsklik op de grond**. Dan staat hij rechtop, de MOLLE-banden naar jou. **Iedereen** opent
  hem met rechtsklik (ook dan met de rits). **Sneak + rechtsklik met een lege hand** pakt hem op: op je rug als die leeg
  is, anders in je inventaris. Kapotmaken: hij valt eraf met alles erin (ook in creative). Hebben twee mensen hem tegelijk
  open, dan zien ze hetzelfde (wat de een pakt, is bij de ander weg).

**Minder OP dan Sophisticated Backpacks**: geen magneet, compacting, void of stack-upgrades (gewone stapels), en er past
**geen rugzak, shulkerdoos, bundel of Ammo Box** in (geen dozen in dozen). Een holster of pouch mag er alleen **leeg** in.

**MOLLE-pouches** (stap 2). Aan de MOLLE-banden van een rugzak hang je kleine pouches: de **Assault Pack** heeft 2 plekken
(op elke zijkant), de **Patrol Pack** 3 (ook een op de voorkant), de **Rucksack** 4 (ook op elke voorzak). Je hangt ze eraan
in het scherm van de rugzak: de strook **MOLLE** rechts (shift-klik met een pouch zet hem op een vrije plek). Je ziet ze op
de rugzak hangen. Een pouch op je rug open je **zonder rits**: in het wiel (linker Alt) staat rechts een knopje per pouch.
Een losse pouch vul je met rechtsklik in je hand. Verven kan zoals de rugzak.
- **MOLLE Mag Pouch** (3 magazijnen of cellen): R toont de magazijnen in je heup-pouch en daarna die in je MOLLE-pouches;
  een uitgeworpen magazijn gaat in je heup-pouch, en als die vol is (of je er geen draagt) in de MOLLE-pouch. Recept: 2
  touw, een ijzerklompje, 3 leer.
- **MOLLE Grenade Pouch** (2 granaten of remote ladingen): het wiel trekt eerst uit je granaatpouch en dan hieruit, en na
  het gooien (of plakken) komt de volgende vanzelf. Recept: 2 ijzerklompjes, een touw, 3 leer.
- **Dump Pouch** (2 stapels hulzen): raapt vanzelf de hulzen rond je voeten op (3 blokken, `dumpPouchRadius`), voor de
  Reloading Bench. Recept: 4 leer en een touw.
- **IFAK** (3 genees-items: gouden appels en drankjes): in het wiel staat elk genees-item als knopje met hoeveel; aanwijzen
  en loslaten = meteen gebruiken (de lege fles komt in je inventaris). Daarna een seconde wachten (`ifakCooldown`).
  Recept: 2 touw, rode kleurstof, 3 leer.
- **Utility Pouch** (4 vakjes): voor wat dan ook, behalve dozen en volle pouches. Recept: 4 leer, een ijzerklompje en een
  touw.

**Van achteren openen** (stap 3). Sluip met een **lege hand** achter iemand die een rugzak draagt en **rechtsklik op zijn
rugzak** (de bovenste helft van zijn lijf; op zijn heupen is het zakkenrollen). Kijk je zo naar zijn rugzak, dan staat er
onder je vizier "Right-click: open ...'s backpack". Je ritst hem open (stilstaan, en zachter dan je eigen rugzak, maar hij
kan het horen). In zijn scherm staat links de meter **NOTICED**: elke greep in zijn rugzak laat hem oplopen (een hele
stapel met shift-klik dubbel, een MOLLE-pouch eraf driedubbel), en als je even niets doet zakt hij weer. **Vol**, of hij
**draait zich om en ziet je**: betrapt. Dan gaat je scherm dicht, hij krijgt een melding met je naam, jij licht een tijdje
op, en je moet even wachten voor je het bij hem weer mag proberen (dezelfde getallen als zakkenrollen, onder `[bypass]`).
Loopt hij weg, of sta je niet meer achter hem, dan gaat je scherm gewoon dicht. Uitzetten kan met `stealAllowed` onder
`[backpacks]`.

**Het lichaam van een speler** (stap 4). Ga je dood (zonder keepInventory), dan valt er niets op de grond: er blijft een
**lichaam** liggen, op zijn buik, met je huid, je harnas aan en je rugzak bovenop. Erin zit alles wat je had, elk ding op
zijn eigen plek: je inventaris en werkbalk, je harnas, je andere hand, je holster, pouches en geweren op je slings. Spullen
met de vloek van verdwijnen verdwijnen, zoals altijd; ervaring valt als bolletjes. Viel je in de void, dan ligt het lichaam
waar je het laatst op de grond stond. Het blijft liggen **tot het leeg is** (ook als iedereen weggaat; wil je dat het na een
tijd verdwijnt: `bodyMinutes`), en je moet het **zelf terugvinden**: geen coördinaten, geen markering.
- **Rechtsklik op het lichaam**: doorzoeken. Iedereen mag eruit halen (erin leggen kan niet). Bovenaan het harnas, de andere
  hand, de holster, de pouches en de geweren; eronder de inventaris op dezelfde plekken. **Sneak + rechtsklik**: meeslepen,
  zoals een DLA-soldaat.
- **Rechtsklik op de rugzak** (het bovenste stuk van zijn rug): openritsen, zoals elke rugzak. **Sneak + rechtsklik op de
  rugzak**: hem eraf halen (3 s stilstaan, `bodyTakePackSeconds`); hij gaat op je rug als die leeg is, anders in je
  inventaris. Hetzelfde met een klik op het **rugzakvakje** rechtsboven in het scherm van het lichaam (sinds 12 november):
  het scherm gaat dicht en je staat 3 s stil, ook als het je eigen lichaam is. Kijk je naar een lichaam, dan zegt een hint
  onder je vizier wat je klik doet.
- **Je eigen lichaam** heeft in het scherm de knop **Everything back**: na 3 s stilstaan (`bodyRestoreSeconds`) zit alles
  weer op zijn plek (je harnas aan, je holster en pouches om, je rugzak op je rug, je werkbalk zoals hij was). Ligt er al
  iets op een plek, dan blijft dat ding in het lichaam. De rugzak gaat altijd mee: draag je er al een, dan komt hij in
  je inventaris.
- Een leeg lichaam verdwijnt vanzelf. Uitzetten kan met `playerBodies` onder `[backpacks]` (dan vallen je spullen weer op
  de grond).

**Verven** in de crafting table, zoals leren harnas: de rugzak met een of meer kleurstoffen (ook gemengd, bijvoorbeeld rood
+ geel = oranje). Nieuw is hij olijfgroen. **Bruin + lichtgroen + groen** (elk één) maakt **camo**: een eigen patroon,
geen mengkleur. Een camo-rugzak met een andere kleurstof wordt weer gewoon die kleur. Wat erin zit blijft.

**Op het Pegboard** (stap 5). Een rugzak hangt op een Pegboard zoals een wapen (rechtsklik ermee op het paneel), met de
banden naar je toe en zijn MOLLE-pouches erop; wat erin zit blijft erin. Een Assault Pack neemt 5 x 6 gaatjes, een Patrol
Pack 6 x 7, een Rucksack 7 x 9, en een losse MOLLE-pouch 3 x 3.

**DLA-soldaten** (stap 5) dragen soms (35 %, `dlaPackChance`) een antracietgrijze Assault Pack. Valt zo'n soldaat, dan
zit zijn rugzak in zijn lichaam, vol buit: patronen (en soms een magazijn), of een energiecel als hij een lasergeweer had,
eten, en soms een onderdeel van een Glock of fakkels.

**How it works**: houd W op een rugzak of een pouch (in je inventaris): "Military backpacks" (de maten, dragen, de rits,
neerzetten, kleuren, van achteren openen en het lichaam) en "MOLLE pouches" (elke pouch).

### Body armor: het vest met plates
Jouw wens (hoofdstuk 109): "body armor waar je plates in kunt steken, hoe sterker de plate hoe minder damage je neemt, de
bodyarmor kan ook mags hebben (3) deze komen bij de ander 6 mags van een magpouch, je kunt op de achterkant van je vest zelf
een tekst zetten zoals 'SWAT'". En (hoofdstuk 111): "maak voor de bodyarmor een eigen workbench, hier maak je alles voor de
armor, de vesten en op een ander tab de plates. Zorg dat je de tekst enkel in de workbench kunt bewerken." De getallen staan
onder `[armor]`.

**De Armor Workbench** maak je in de crafting table: bovenaan polymeer, leer, polymeer; in het midden ijzer, een crafting
table, ijzer; onderaan twee keer ijzer. Rechtsklik opent hem, met drie tabbladen bovenaan:
- **Vests** en **Plates**: een tegel per ding dat je kunt maken (een groene rand: je hebt alles bij je). Klik een tegel en
  rechts zie je wat hij kost (wat je hebt / wat nodig is, groen of rood) en hoe vaak je hem kunt maken; **Make** haalt het
  materiaal uit je inventaris (ook je tweede hand) en geeft je het vest of de plate. Vesten en plates maak je **alleen hier**,
  niet meer in de crafting table.
- Op **Plates** ook **een plate herstellen** (in plaats van het aambeeld): leg hem in het vakje, je ziet welk materiaal en
  hoeveel; **Repair** neemt zoveel als nodig (en als je hebt), elk stuk een kwart. Ook een gebarsten plate wordt zo weer heel.
- **Customize**: leg je vest in het vakje. Je ziet het vest van achteren met je tekst. Rechts **de tekst op je rug** en zijn
  kleur (gratis), en **de kleur van het vest**: elke kleur die je klikt kost een kleurstof van die kleur (een kleur die je
  niet bij je hebt is donker), **Camo** kost een bruine, een lichtgroene en een groene. De plates, de magazijnen en de tekst
  blijven zitten.
De werkbank bewaart zelf niets: wat je in een vakje laat liggen, krijg je terug als je het scherm sluit.

**De Plate Carrier** is een tactisch vest: een plate-tas voor en achter, schouderbanden, een cummerbund om je middel, drie
magazijnvakjes op je buik en op je rug een zwart klittenbandvlak voor je eigen tekst. Nieuw is hij antracietgrijs.
Op de werkbank: 5 leer, een touw en 3 polymeer.
- **Dragen** (jouw keuze): in een **eigen vest-vakje**, over je borstplaat of de Tech Suit. Het vakje staat links naast het
  vakje van je borstplaat, net buiten het inventarisscherm (de rij onder het craftraster is vol); met Curios is het het slot
  "body". **Sneak + rechtsklik** met een vest in je hand trekt het meteen aan (een vest dat je al droeg komt in je hand).
- Je ziet het op je lijf, met de magazijnen die boven uit de vakjes steken en je tekst op je rug. Over een borstplaat is
  het een maatje groter. Een rugzak hangt over het vest (en dekt dan je tekst af, zoals echt), een geweer voor je borst en
  je keycard hangen ervoor.

**De plates** (jouw keuze: een voor en een achter). Vier soorten, van zwak naar sterk; hoe sterker, hoe meer van een treffer
hij tegenhoudt (`plateReduction`) en hoe langer hij meegaat (`plateDurability`: hoeveel schade hij in totaal tegenhoudt):

| Plate | Niveau | Houdt tegen | Gaat mee (schade) | Op de werkbank |
|---|---|---|---|---|
| Polymer Plate | IIIA | 25 % | 50 | 6 polymeer |
| Steel Plate | III | 40 % | 80 | 5 stalen staven en 1 polymeer |
| Titanium Plate | III+ | 55 % | 120 | 5 titanium en 1 polymeer |
| Netherite Plate | IV | 70 % | 200 | een **hele** Titanium Plate en 2 netherite |

- **Van welke kant**: komt een treffer van voren (de schutter of de ontploffing ligt voor je lijf), dan vangt de
  voorste plate hem op; van achteren de achterste. Zonder plate aan die kant komt hij helemaal aan. Een **headshot** gaat
  langs beide plates (een kogel en een laserstraal weten waar ze raakten, een pijl ook).
- **Wat telt**: wat geschoten wordt of ontploft: kogels, lasers (van een geweer, een torentje, een drone of een robot),
  pijlen en ontploffingen. Vallen, vuur, lava, verdrinken, honger, magie en de leegte niet. En **geen klappen**
  (hoofdstuk 139): de klap van een zombie, een bewaker of een zwaard gaat langs de plate; hij houdt er niets van tegen en
  slijt er ook niet van (daar is je gewone harnas voor). De plate komt na je gewone harnas: eerst haalt je borstplaat
  zijn deel eraf, dan de plate van wat overblijft.
- **Slijten** (jouw keuze): wat een plate tegenhoudt, kost hem duurzaamheid (het balkje onder het item). Is hij op, dan is hij
  **gebarsten** (het plaatje toont de barsten) en houdt hij niets meer tegen. Je hoort een doffe tik als een plate een treffer
  opvangt (de schutter ook) en een krak als hij barst, met een regel boven je werkbalk.
- **Herstellen**: op de **Armor Workbench** (tabblad Plates) met zijn eigen materiaal (polymeer, staal, titanium of
  netherite); elk stuk herstelt een kwart. Een aambeeld (alleen een naam geven kan daar) of twee plates in de crafting
  table doen het niet. Of steek een andere in.
- **In beeld**: draag je een vest, dan staan links naast je hartjes twee kleine plates (voor en achter) in de kleur van hun
  materiaal, met eronder hoe heel ze zijn (groen, oranje, rood); een gebarsten plate heeft een rood kruis.

**Het scherm van het vest**: rechtsklik met het vest in je hand, of (gedragen) de knop **Vest** in het wiel (linker Alt).
Op één rij de plate voor, de plate achter en daarnaast de drie magazijnen; eronder je inventaris. Hoe versleten een plate is,
zie je aan het balkje op de plate zelf. **Rechtsklik met een plate in je hand** terwijl je een vest draagt, steekt hem er
meteen in: voorop als daar niets (of een gebarsten plate) zit, anders achterop.

**Drie magazijnen** (of energiecellen). Jouw wens: "deze komen bij de ander 6 mags van een magpouch". **R** toont ze na de
magazijnen in je Magazine Pouch en voor die in de MOLLE-pouches op je rugzak; een leeg magazijn na het herladen en
wegsteken (onderaan in het wiel) vullen ook in die volgorde: eerst je pouch, dan je vest, dan de MOLLE-pouches.

**De tekst op je rug** (SWAT, POLICE, SECURITY...): hooguit 12 tekens, in een van de 16 kleuren van Minecraft. Je typt hem
**alleen op de Armor Workbench** (tabblad Customize, jouw wens) en ziet hem meteen op het vest ernaast. Een korte tekst staat
groot op het klittenbandvlak, een lange kleiner.

**Kleuren** (jouw keuze, op de werkbank): de eerste kleur op een nieuw vest (of op camo) is precies die kleur; elke volgende
kleurstof mengt erbij zoals bij leer. **Bruin + lichtgroen + groen** is **camo**. De crafting table verft het vest niet meer.

**Op het Pegboard**: het vest hangt met zijn rug (en je tekst) naar je toe, 5 x 6 gaatjes; een losse plate 3 x 4.

**DLA-soldaten** dragen soms (30 %, `dlaVestChance`) een antracietgrijs vest met **DLA** in het rood op de rug, met
twee plates (meestal staal, soms polymeer of titanium, al wat versleten) en soms een magazijn van hun wapen. Hun plates
vangen jouw schoten op zoals de jouwe: mik op het hoofd. Na hun dood ligt het vest in hun lichaam.

**In de buit**: de kisten van de bunker (polymeer en staal, in de slaapzaal soms een vest), zijn kluis (staal en titanium,
soms een vest), de toren van DLA (staal en titanium) en zijn kluis (titanium, zelden netherite, soms een vest).

**Het lichaam van een speler** heeft een vakje voor je vest (naast je keycard), en je ziet het vest op het lichaam liggen,
met de tekst naar boven. **Everything back** trekt het je weer aan.

**How it works**: houd W op het vest, een plate of de werkbank: "Body armor" (twee animaties: het vest en de plates, en de
Armor Workbench).

### Prestaties (advancements)
De mod heeft een eigen prestatieboom die je door het spel leidt, van je eerste computerchip tot
vliegen met het harnas. Open je prestaties (standaard **L**) en kijk bij **DLA**.

Sommige krijg je vanzelf als je iets maakt; andere kent de mod zelf toe op het moment dat het
gebeurt — je eerste drone de ruimte in sturen, een satellietaanval, een drone verliezen, met het
harnas vliegen.

### Het harnas
Het harnas maak je aan de **harnas-werkbank** (zie hieronder): een **borstplaat**, **broek** en
**laarzen** (netherite, computerchips, amethist, ijzer, redstone). Er is geen
helm: die plek is van de bril, en dat is de bedoeling — **zonder de bril doet het harnas niets
bijzonders**. Het is dan gewoon een goed pak metaal. De bril levert de stroom; het harnas heeft
geen eigen batterij.

Het harnas heeft een eigen 3D-vorm: een reactor op je borst die blauw gloeit (ook 's nachts),
borst- en buikplaten, een rugplaat, schouderplaten, onderarmbeschermers, kniestukken en
laarzen met een gouden neus.

Met de bril op en energie erin:

- **Schade**: elk gedragen stuk haalt 20% van elke klap weg, dus met het hele pak 60% — bovenop
  de gewone bescherming. Dat betaalt je bril per treffer.
- **Vliegen**: met alle drie de stukken heb je stuwraketten. **Dubbel op spatie** zet ze aan
  (nog eens dubbel spatie zet ze uit; landen doen ze vanzelf). Het is geen creative-vliegen:
  je hebt vaart. **W/S** stuwt je de kant op waar je **kijkt** (ook omhoog of omlaag),
  **A/D** opzij, **spatie/shift** stijgen en dalen, en **sprint** is de naverbrander. Snelheid
  bouwt langzaam op en loopt uit als je loslaat, het beeld helt over in de bochten en vlak
  boven de grond remt het harnas zelf af. Links van je vizier staan je snelheid en hoogte.
  Stilhangen kost 12 energie per seconde, vooruit vliegen 26, de naverbrander 45. Raakt je
  batterij leeg, dan val je gewoon uit de lucht — hou hem dus in de gaten. Een klap terwijl je vliegt duwt je
  opzij, maar je blijft vliegen (tot 28 november schoot je bij elke klap, en bij de terugslag van je eigen laser cannon,
  keihard omlaag: de server stuurde je dan de valsnelheid die hij zelf voor je bijhield). Onder je laarzen
  branden blauwe straalvlammen (langer en feller als je harder gaat); iedereen ziet ze. Van
  buitenaf zie je geen loopbeweging: wie vooruit vliegt, helt voorover tot bijna liggend, met
  de benen recht, en de vlammen wijzen dan langs je lichaam naar achteren.
- **Landen**: de laarzen vangen elke val tot 40 blokken helemaal op.
- **Onder water ademen** (sinds hoofdstuk 181): met het hele harnas (alle drie de stukken) en energie in je bril
  loopt je luchtbalk niet leeg zolang je ogen onder water zijn. Het kost 40 energie per seconde (`[suit]
  breathCostPerSecond`, 0 = gratis). Is je batterij leeg, of mis je een stuk, dan verdrink je gewoon weer.
- **Laser cannon** (G > Combat): zet de laser cannon **aan of uit**. Staat hij aan,
  dan is je aanvalsknop (linkermuisknop) de laser cannon: klikken vuurt, ingedrukt houden vuurt
  elke seconde. Slaan en blokken breken gaat dan niet; zet hem uit om weer te hakken. Rond je
  vizier staat een ring die na elk schot weer volloopt. Een stoot raakt alles op zijn weg en
  duwt het een stukje weg, tot 24 blokken ver. Je hebt de borstplaat nodig (daar zit de
  reactor) en het kost 200 energie per stoot. Met een lege hand zie je je arm omhoog gaan,
  de hand geknikt met een gloeiende handpalm; bij een schot flitst hij op en slaat je arm
  terug. Anderen zien je arm vooruit wijzen en je handpalm oplichten als je schiet.
- **Mini-raketten** (G > Combat, of zeg "fire rockets"): een salvo van zes
  raketten uit twee buizen op je rug. Daarvoor heb je een **raketpakket** nodig: craft het met
  een **DLA-onderdeel** in het midden, een computerchip eronder, buskruit en ijzer. Trek de
  borstplaat aan en klik rechts met het pakket in je hand; dan zit het vast op DIE borstplaat
  (de tooltip zegt "Rocket pack installed") en zie je de buizen op je rug. De raketten gaan
  om de beurt links en rechts weg, waaieren uit en draaien dan naar hun doel: je
  **gemarkeerde doelwitten** (G > Drones > Mark target; ze worden verdeeld), anders **wat je aankijkt**, anders de
  **plek waar je kijkt**. Ze ontploffen zonder blokken te slopen en raken jou, je team en je
  drones nooit. Je hebt het hele harnas nodig; een salvo kost 900 energie en daarna moet het
  pakket 12 seconden herladen (links in de HUD: ROCKETS). Munitie is er niet. Meer raketten of
  sterkere raketten? Bouw een **Rocket Magazine** of **Rocket Warhead** in (zie de werkbank).

### De harnas-werkbank (DLA's lab)
Craft een **Suit Workbench** (computerchips, een redstoneblok, een crafting table, een aambeeld en
ijzer), of gebruik die in het lab van een DLA Tower. Hij heeft **stroom** nodig: een stroomkabel
naar een zonnepaneel of warmtegenerator, of er direct tegenaan.

Er is **geen scherm**: boven de werkbank zweeft een stuk van het harnas als een blauw **hologram** dat
langzaam ronddraait (zonder stroom flikkert het). Er staat **één stuk tegelijk**: het gekozen stuk, en
elk stuk zweeft op dezelfde hoogte, met zijn onderkant een halve blok boven de werkbank.
**Rechtsklik op de werkbank zelf** gaat naar het volgende stuk (borstplaat, broek, laarzen, **bril**,
en dan weer de borstplaat), **sneak + rechtsklik** naar het vorige. Dat werkt wat je ook vasthoudt.
Kijk je naar de werkbank, dan zegt het kaartje naast je vizier welk stuk gekozen is en welk stuk een
klik kiest. **Kijk naar het stuk dat erboven zweeft**: het licht op, en het kaartje zegt wat een
**rechtsklik** zou doen. Werkt de werkbank aan een ander stuk, dan loopt dat gewoon door (het kaartje
bij de werkbank laat zien hoe ver hij is).

- **Bouwen** (lege hand, of iets anders dan harnas of upgrades): klik op een stuk dat nog een
  hologram is. Het kaartje laat zien wat het kost en wat je bij je hebt (groen = genoeg, rood = te
  weinig). De materialen komen uit je **rugzak** (je hotbar, de rest van je inventaris en je tweede
  hand; in creative is het gratis). Het stuk bouwt zich plaatje voor plaatje op in het hologram,
  met een scanring die op en neer gaat. Klaar? Dan **vliegt het naar je toe** en gaat het meteen
  aan (heb je daar al iets, dan komt het in je rugzak). Ben je intussen verder dan 24 blokken weg,
  dan blijft het op de werkbank liggen. Het harnas kun je niet in de crafting table maken.
- **Neerleggen**: houd een stuk harnas vast en klik op het hologram: het ligt dan echt (in zijn
  eigen kleuren) op zijn plek, en dat stuk wordt gekozen, zodat je het ziet liggen. Lag daar al een
  stuk, dan wisselen ze.
- **Pakken**: klik met een lege hand op een stuk dat erop ligt: het vliegt naar je toe. Het kaartje
  laat zien welke upgrades erin zitten.
- **Upgraden**: houd een upgrade vast en klik op het stuk (dat moet erop liggen). Het kaartje zegt
  of hij past. Het item draait om het stuk en krimpt erin weg, en een ring loopt vol. De upgrades
  (te craften met computerchips, en soms te vinden in de kisten van een DLA Tower):
  - **Thruster Upgrade** (in de laarzen, tot 3): sneller vliegen en minder energie.
  - **Armor Plating** (in elk stuk, tot 2 per stuk): het harnas houdt meer schade tegen.
  - **Laser Cannon Capacitor** (in de borstplaat, tot 2): een sterkere laser cannon.
  - Het **raketpakket** kan hier ook in de borstplaat (of met een rechtsklik, zie boven).
  - **Rocket Magazine** (borstplaat met raketpakket, tot 3): 2 raketten meer per salvo (tot 12).
    Craft: ijzer, buskruit, computerchips en een trechter.
  - **Rocket Warhead** (borstplaat met raketpakket, tot 3): 40% meer schade per raket. Craft:
    ijzer, blazepoeder, computerchips en TNT.
  - **De bril** (sinds 6 november): leg hem op het hologram (het vierde stuk, na de laarzen) en
    bouw er een **Battery Upgrade**, **Scanner Upgrade** of **Drone Upgrade** in, net zo. Een bril
    bouwen kan hier niet: die ligt in de kluis van een DLA Tower.
  In de tooltip van een stuk harnas zie je ook welke upgrades erin zitten.
- De werkbank doet één ding tegelijk. Breek je hem af, dan vallen alle stukken eruit, en ook de
  upgrade of de materialen van wat hij aan het maken was.
- Een werkbank uit een oudere versie (met vakjes) legt het stuk uit zijn werkvak op het hologram
  en laat de rest van zijn spullen eruit vallen.

### De HomeChargingPad (vroeger: Landing Pad)
Een **HomeChargingPad** zet je neer en is van jou (die op het dak van een DLA Tower is van
wie de toren gehackt heeft). Het groene ruitje met de afstand in je HUD is weg (hoofdstuk 140);
land je erop met de stuwraketten aan, dan zegt I.M.T "Welcome home". Zolang je erop staat
(5 x 5 blokken), laadt je bril op en wordt je harnas gerepareerd.
- **Rechtsklik** opent zijn scherm: een eigen **batterij**. Die vult de pad langzaam (2 000 FE per
  seconde) met wat het net **over** heeft (net als het laadstation laat het de helft van de
  generatoren voor de rest). Sta je erop, dan laadt hij je bril eerst uit die batterij (16 000 FE per
  seconde) en pas daarna rechtstreeks uit het net (4 000 FE per seconde).
- In het vakje **Cells** passen tot 4 **Battery Upgrades**: elke maakt de batterij 150 000 FE
  groter (standaard 100 000 FE). Breek je de pad af, dan vallen ze eruit.

### Holotafel
Craft een **holotafel** (getint glas, amethist, een computerchip en ijzer) en zet hem neer. Hij
projecteert een hologram boven zich dat langzaam ronddraait (als hij **stroom** heeft; zonder
stroom knippert er alleen een rood ringetje). Je hebt er **geen bril** voor nodig, behalve voor
wat van I.M.T is: je **waypoints** op de kaart, en de standen **Arsenal** en **Satellite**.
Zonder bril staat daar een rood kruis met "I.M.T glasses required" (iedereen ziet het
volgens zijn eigen bril). Bedienen:

| Wat je doet | Wat er gebeurt |
|---|---|
| **Rechtsklik** (lege hand) | Het instelscherm |
| **Rechtsklik met een voorwerp** | Laat het recept van dat voorwerp zien |
| **Sluipen + rechtsklik** | Meteen de volgende kleur, zonder scherm |

In het **instelscherm** kies je wat hij laat zien, de kleur (dezelfde zes als de rayshields),
hoe ver de kaart reikt (24, 48, 96 of 160 blokken), hoe groot het hologram is (klein, normaal,
groot) en of hij ronddraait. Je ziet het hologram achter het scherm meteen veranderen, dus er
is geen opslaan-knop. Met **Take off** haal je het voorwerp weer van tafel.

Vijf standen:

- **Map** — een reliëfkaart van 96 bij 96 blokken rond de tafel: hoe hoger de grond, hoe hoger
  en feller het staafje. Je waypoints staan er als gekleurde paaltjes in (met de bril op), en het leeft:
  spelers zijn witte stipjes, vijanden rode, dieren groene.
- **Blueprint** — het recept van wat je op tafel legt, als zwevend 3x3-rooster met het
  resultaat erboven. Mag een onderdeel uit een hele groep komen (bijvoorbeeld "een ijzerstaaf"),
  dan wisselen de mogelijkheden elkaar af. Bestaat er geen recept (zoals bij de bril), dan zie
  je een rood kruis.
- **Arsenal** — je drones cirkelen om een bolletje, als kleine hologrammen van het echte
  drone-model. Groen is heel, oranje heeft een tik gehad, rood is bijna op; een drone die
  onderweg is knippert.
- **Satellite** — je satelliet groot als hologram, met alle onderdelen van zijn upgrades
  (langere zonnepanelen, kanon, raketkokers, grotere schotel...). De ring eronder heeft zes
  stukken, één per upgrade, met tien streepjes: fel wat je al hebt.
- **Ores** — de ertsen in de grond onder de tafel (tot 16 blokken opzij en 48 diep) als
  gekleurde blokjes in een doorzichtig blok aarde, in de kleuren van de ertsscanner. Diamanten
  en smaragden knipperen, kolen en koper zijn zwakker. Het witte puntje is de tafel.

Zonder bril doet de tafel niets.

### Muziek (Spotify)
Zeg *"I.M.T, speel Thunderstruck van AC/DC"*. Ook: pauze, verder, volgende, vorige en
*"wat speelt er"*.

Eenmalig instellen (G > Tech > Muziek legt het ook stap voor stap uit):
1. Ga naar `developer.spotify.com/dashboard` en maak een gratis app ("Create app").
2. Vul als **Redirect URI** exact in: `http://127.0.0.1:8899/imttech`
   (in het muziekscherm staat er een knop **Kopieer** naast, dan kun je hem plakken)
3. Kopieer het **Client ID** van die app in het muziekscherm.
4. Klik **Koppelen**: je browser opent, je logt in bij Spotify, klaar.

Je wachtwoord komt nooit in de mod: je logt in op de site van Spotify zelf. De mod bewaart
alleen een token in `config/imttech-spotify.json`. Spotify moet ergens open staan (pc,
telefoon of speaker), want daar speelt de muziek. Starten van muziek werkt alleen met Premium.

### Stem en spraakbesturing
Via **G > Systems** installeer je de stem (Piper) en de spraakbesturing. Push-to-talk is **Z**.
Praat I.M.T terwijl jij begint te praten, dan zwijgt ze meteen. In **G > Systems >
Voice text** zet je aan of uit of je in de HUD ziet wat je zei en wat zij antwoordt.
Alle zinnen kun je zelf aanpassen in **G > Systems > Commands** (of in
`config/imttech-voice.json`).

**Sinds 27 november: geen dubbele zinnen, en een zin voor elke functie.**
- **Elke functie van je bril heeft een zin.** Wat alleen in het G-menu of op een toets zat, kan nu ook met je stem: de
  illusies ("fake wall", "fake army", "cloak", "stop illusions"), het laserkanon ("arm the laser cannon", "laser
  cannon off"), "next formation", "cable xray", "cable signals", "power flow", "zone border", "toggle coordinates",
  "number style", de schermen ("open arsenal", "open satellite", "open redstone", "open music", "open datacenter",
  "open brain", "open commands"), "voice text", "voice on" en "voice off", en "transfer ownership". Met opzet niet:
  spraakbesturing zelf uitzetten (je krijgt haar dan niet meer aan met je stem) en inzoomen (een toets die je vasthoudt).
- **Geen zin betekent twee dingen.** In de oude lijst stonden 28 zinnen dubbel, en dan won gewoon wat eerst in het
  bestand stond. Wat nu anders is: "send a drone" stuurde de hele zwerm (zeg "send one drone" voor één drone); "blow it
  up" is weer de precisieraket en niet het bombardement; "status" en "sitrep" geven het statusrapport, "report" het
  rapport van je spionagedrone; "drone camera" en "scout drone" zijn de verkenningscamera, "spy drone" de
  spionagedrone; "xray" is de kabel-xray en niet meer de radar.
- **"Rayshield" is je eigen schild** ("rayshield on", "rayshield off", "rayshield" wisselt). Een rayshield-emitter
  schakel je met zijn naam ("turn on gate 1"), en als die naam botst: "device ... on".
- **"Lights on" is geen nachtzicht meer** ("light" en "lamp" waren synoniemen van nachtzicht). Daardoor zette "turn on
  light switch 1" je nachtzicht aan in plaats van je lichtschakelaar. Nachtzicht: "night vision on", "it's too dark".
- **Een zin die al bestaat, wordt geweigerd.** In G > Systems > Commands typ je een nieuwe zin in het vak onderaan
  rechts. Terwijl je typt, staat eronder "Free" (groen) of "Already exists: <commando>" (oranje). Druk je toch op
  Enter, dan komt hij er niet bij en zegt I.M.T dat erbij. "Bestaat al" kijkt zoals zij luistert: zonder vulwoorden en
  met synoniemen ("Shields UP!" is hetzelfde als "shields up").
- **Het scherm**: de zinnen van een commando staan onder elkaar, elk met een × om hem weg te halen. Een commando met
  een dubbele zin heeft een uitroepteken in de lijst, en opslaan kan pas als die weg is. Het keuzescherm voor een
  actie heeft een knop per groep, de uitleg achter elke actie, een zoekvak, en je kunt erin scrollen (de onderste
  negen acties van Combat kon je vroeger niet kiezen: ze vielen van het scherm).
- **Je eigen zinnen blijven.** Je bestand wordt bijgewerkt naar de nieuwe lijst: je eigen commando's, zinnen die je
  bij een standaardcommando zette, wat je weghaalde en je eigen synoniemen blijven zoals ze waren, en de nieuwe
  commando's komen erbij. Botst een eigen zin met een nieuwe standaardzin, dan blijft de jouwe. Het oude bestand blijft
  ernaast staan als `imttech-voice-v4.json.old`.
- Met het **AI-brein** aan (lokaal of Claude) gaat een zin naar het brein, niet naar deze lijst. Uitzondering: de
  schermen ("open arsenal"...), "voice text", "voice on/off" en "transfer ownership" kent het brein niet (zo blijft zijn
  lijst kort genoeg voor het lokale model, en je bril vrijgeven mag nooit een gok zijn). Zeg je zo'n zin zoals hij in de
  lijst staat, dan gaat hij rechtstreeks naar het woordenboek.
Let op: I.M.T kan alleen nadenken met een **datacenter** (server racks bij een
beveiligingskern waarmee je je bril verbond, zie "Het datacenter" en "Je bril verbinden met een security core"); zonder
luistert ze niet. In creative hoeft het niet.

### JEI (het receptenboek)

Heb je de mod **JEI** erbij, dan helpt hij met de dingen van I.M.T die geen gewoon recept hebben (zonder JEI werkt alles zoals altijd):

- **Gunsmith Table**: al haar recepten (de onderdelen van de Glock en andere wapens, ook die van de lasergeweren, de sling, magazijnen). Druk in je inventaris met je muis op een onderdeel op **R**. De Laser Workbench staat erbij als plek om lasergeweer-onderdelen te maken.
- **Armor Workbench**: de vesten en de plates.
- **Polymerizer**: kool + water wordt polymeer (de getallen komen uit je config).
- **Crusher**: buskruit, een koperstaaf en een gebarsten blok.
- **Electric Furnace**: staat bij alle gewone smeltrecepten (op **U** bij een oven).
- **Reloading Bench, Suit Workbench en Compactor**: een korte uitleg (op **U** bij het blok).

Alleen een scherm bekijken zonder JEI? Dan zie je er niets van; er staat niets extra in je menu.

---

### Loggen doe je zelf (hoofdstuk 184)

Niets komt vanzelf in Logs: geen kaartlezers, camera's, deuren, logins, alarmen of fouten. Alleen `log("...")` en
`flag("...")` in een diagram bewaren een regel. Een gebeurtenis start je regels, met `log.text` (wat er gebeurde) en `log.kind`:

| Gebeurtenis | Wanneer |
|---|---|
| `when entry:` | een lezer, paneel, knop of hendel wordt gebruikt |
| `when connected:` | iemand logt in of verbindt (kern, computer, telefoon, bril, van ver) |
| `when weird_connection:` | onbekende laptop aan een kabel, achterdeur, iets wat naar buiten gaat, inbraak |
| `when wrong_password:` | een fout wachtwoord, code of PIN |
| `when trap_opened:` | een valstrikbestand gaat open |
| `when file_copied:` / `when program_installed:` | naar of van een SD-kaart |
| `when system_changed:` / `when changed:` / `when zone_changed:` | systeem / apparaten, diagrammen, keycards / de zone |
| `when emergency:` | brand, hitte, een doorgebrand onderdeel of een explosie |

`when logged:` vangt alles. Camera's hebben ook `when seen:` en `when recognized:`. Een fout in je eigen code zie je in
Messages op de kern, niet in Logs.

### De Browser: IMT BrowsingPower (hoofdstuk 152 en 183)

Hij begint op een startpagina met een zoekbalk. Typ woorden en druk op Enter (of klik **All tutorials**): je ziet de tutorials die
alle woorden bevatten. Klik een titel om hem te openen, **<** gaat terug. Het is geen echt internet.

Op de beveiligingskern (niet op een Computer of de telefoon) staat de app **IMT BrowsingPower**, het icoontje met de **W**. Hij
vervangt het Help-paneel van de app Logic. Links staan de tutorials per groep (Doors and readers, Devices, Alarms and
messages, Names and repeating, Robots, squads and training, Watching your base, RC Car and storage); scrol met het muiswiel.
Rechts staat wat de tutorial doet en **het ene nuttige voorbeeld**, als **Code** of als **Blocks** (dezelfde code, door het
spel omgezet in blokjes). Heeft een tutorial een onderwerp in **How it works**, dan staat er een knop naar toe. Je kunt de
code niet aanpassen of kopieren: typ hem zelf in Logic (Ctrl+Spatie helpt je daar). Elk voorbeeld wordt door een test door
dezelfde parser gehaald als je eigen code, dus het werkt altijd.

## 6. Waar staan de instellingen?

| Bestand | Wat |
|---------|-----|
| `config/imttech.toml` | **Alle getallen van de mod** (ruim 390), in hoofdstukken: wat mag er (`[rules]`: hacken, zakkenrollen, raids aan/uit), de bril, **alle stroom** (`[power]`: wat elk blok opwekt, opslaat en gebruikt), drones, de satelliet **per upgrade-niveau**, harnas, torentjes, beveiliging, datacenter, wat de bril van je datacenter vraagt (`[uplink]`), granaten en lasers, de Glock 19 (`[guns]`), guard robots, DLA, de bewakers zoals in Hitman (`[guards]`: zien, horen, de radio, het team, lichamen, de sluipaanval), de rugzakken (`[backpacks]`: de rits, traag lopen met de rugzak open), raids... |
| `config/imttech-client.toml` | Stem, spraaktekst, Spotify Client ID, GPU voor de AI, hoe stroom en grote getallen eruitzien (`powerUnit`, `numberStyle`), hoe hard alle geluiden van de mod zijn (`imtVolume`: de balk I.M.T Technology in Opties > Muziek & geluid; 0,5 = standaard, 1 = zo hard als vroeger, 0 = uit), de Speakers (`customAlarmSounds = false`: altijd de ingebouwde sirene), de rand van zones (`zoneBorder`) |
| `config/imttech-voice.json` | Alle spraakcommando's (zelf uit te breiden) |
| `config/imttech-spotify.json` | Je Spotify-token (niet delen) |
| `src/main/java/.../config/ImtConfig.java` | De standaardwaarden van al die getallen, met uitleg in het Nederlands, plus een paar vaste getallen die niet in het `.toml`-bestand kunnen |

`imttech.toml` geldt voor **al je werelden** (op een server: de map `config` van de server;
spelers krijgen de getallen van de server vanzelf mee). Moet **één
wereld** anders zijn, bijvoorbeeld "in deze wereld is de satelliet te sterk"? Kopieer het bestand
naar `<wereld>/serverconfig/` en pas het daar aan: die kopie gaat voor. Het spel leest het bestand
opnieuw als je het opslaat terwijl je speelt; je hoeft niets te herstarten.

**Alle getallen** mogen **kommagetallen** zijn, overal: `0.05` per tick is 1 per seconde. Energie telt
precies mee (ook in de batterij van de bril). Tijden in ticks en aantallen worden afgerond, want een halve
tick of een halve drone bestaat niet; seconden en minuten worden eerst omgerekend, dus `0.5` seconde is
echt 10 ticks.

**Is er genoeg stroom?** Open een generator: naast het scherm staat het overzicht van **het hele net**
waar hij aan hangt. Wat alle generatoren samen maken, wat alle apparaten gebruiken, wat erin zit, en het
oordeel: groen = genoeg (met hoeveel er over is), oranje = je teert in op wat er opgeslagen is (met hoe
lang dat nog duurt), rood = een apparaat krijgt zijn stroom niet. Het net meet steeds 6 seconden, dus na
het neerzetten duurt het even.

In de schermen van de **generator**, de **koepel** en de **Arc Lamp** zit een knopje **/tick**. Klik erop om
stroom te zien **per tick, per seconde, per minuut of per uur**. De keuze geldt meteen voor alle schermen
(ook het verbruik in het G-menu en de app Zones) en blijft bewaard (`powerUnit` in `imttech-client.toml`).

Het knopje **ernaast** (in de generator en de Power Battery links van /tick, in de koepel en de Arc Lamp ook)
kiest hoe **grote getallen** eruitzien: **5000**, **5 000** (de standaard), **5.000** (dan staat er een
komma in kommagetallen: 0,5), **5,000** of kort: **5k**, **1.73M**, **3G**. Op het knopje staat 5000 in
de stijl die je nu hebt. Het kan ook via **G > Information > Numbers**. Het geldt voor alle stroomgetallen:
de schermen (ook de HomeChargingPad en het laadstation), de tooltip van de bril, de kosten in het
G-menu, en ook de meldingen van I.M.T ("Not enough energy. Required: 1 500 FE."): je spel vertelt de
server welke stijl je hebt, dus op een server ziet iedereen zijn eigen keuze. De stem leest de getallen
gewoon als getal. Past een getal niet in een scherm, dan staat het er kort (bv. "45.7k"). Bewaard als
`numberStyle` in `imttech-client.toml` (PLAIN, SPACE, DOT, COMMA of SHORT).
Let op: verander je een standaardwaarde in `ImtConfig.java`, dan verandert een bestaand
`imttech.toml` niet mee. Pas dan het `.toml`-bestand aan, of gooi het weg (dan maakt het spel een
nieuw).

Sommige getallen zijn een **rijtje per niveau**. Zo staat de herlaadtijd van de satelliet voor
upgrade Recharge niveau 0 tot en met 10 onder `[satellite]` als
`cooldown = [1800, 1692, 1584, ...]` (in ticks: 20 = 1 seconde). Verander de getallen, maar laat
het aantal hetzelfde; anders gebruikt de mod het standaardrijtje.

De oude bestanden `imttech-balance.toml` en `imttech-server.toml` doen niets meer; je mag ze
weggooien.

Een nieuw getal instelbaar maken (voor jezelf als modder): zet het in `ImtConfig.java` in het
juiste hoofdstuk, zonder `final`, met `@Tunable("Engelse uitleg")` erboven. Het staat dan vanzelf in
`imttech.toml`.

**Lag op een server?** (hoofdstuk 134) "Can't keep up!" in de console komt pas als de server meer dan
2 seconden achterloopt; een server die elke tick net te traag is, of een verbinding die vol zit, merk je wel
maar ziet de console niet. Zo zoek je het uit:
- **Meten op de server**: zet de mod **spark** (alleen op de server nodig) erbij en typ tijdens de lag
  `/spark profiler start --timeout 120`. Na 2 minuten krijg je een link met precies wat de server bezighoudt.
  `/spark tps` laat zien hoe lang een tick duurt (onder 50 ms is goed).
- **In je eigen spel**: F3 + 2 is de grafiek van je beelden (frametijd), F3 + 3 die van ping en bandbreedte.
  Pieken in de bandbreedte wijzen naar de server of de verbinding, pieken in de frametijd naar je eigen pc.
- **Je eigen instellingen**: een render distance van 32 laat je pc 4 keer zoveel tekenen als 16 (en als de
  server het toelaat, laat het de server ook veel meer laden en sturen). Op een server is 12 tot 16 genoeg;
  zet entity distance op 100% en biome blend op 2 of 3.
- **De server zelf**: `view-distance` 10 tot 12 en `simulation-distance` 6 tot 8 in `server.properties`.
- **Knoppen in `imttech.toml`** om te proberen: `[security] zoneChunkLoading = false` (zones blijven dan niet
  meer geladen als niemand in de buurt is), `[network] flowSeconds = 0` (geen stroomstreepjes meer over de
  kabels), `[network] cameraFeedMax` lager (minder camerabeeld tegelijk), `[power] arcLampRetryTicks` hoger.
- **Uit de server gegooid met "Connection reset"?** Kijk in de console of `logs/latest.log` van de server op
  dat tijdstip naar de regel `<naam> lost connection: ...` (en wat erboven staat), of de server opnieuw
  opstartte ("Starting minecraft server"), en in de map `crash-reports`.

---

## 7. Alles in één keer bekijken: de showcase

```
python tools/showcase.py
```

Het spel start meteen op in een testwereld (dat duurt een halve tot een hele minuut). Intussen
zie je alleen de **versies** (x.y, nieuwste eerst, met een `*` waar iets nieuws bij zit). Het script vraagt
`Welke versie?`:

| Wat je typt | Wat je krijgt |
|---|---|
| `2.33` of `2.0-2.9` | de tabel met alleen die versie(s) |
| `a` | de tabel met alles, per deel |
| `drones` | de tabel van een deel (een stukje van de naam is genoeg: `bril`, `harnas`, `vijanden`...) |
| `n` | meteen alle nieuwe functies |
| `3 7 12` of `10-15` | meteen die functies |

Bij een tabel kies je dan: Enter = alles uit die tabel, nummers, `n` = de nieuwe daarvan, `b` = terug
naar de versies. 1.0 en 1.1 zijn wat vóór 12 november 2.0 en 2.1 heette. Bij een nieuwe functie hoort
boven haar `add(...)` een regel `// versie x.y`.

Een functie gaat uit NIEUW zodra je hem bekeken
hebt: hij speelde tot het eind, of je stopte hem pas na 8 seconden. Wat je meteen overslaat,
blijft nieuw. Wat je gezien hebt staat in `showcase-gezien.json`; gooi dat weg en alles is
weer nieuw.

Daarna vraagt het `Wil je een pauze tussen elke functie (Y/n):`. Druk gewoon op Enter voor ja
(wat in HOOFDLETTERS staat is de standaard), of typ `n`. In je terminal staat bij elke functie
de naam en waar je op moet letten; wat I.M.T zegt, verschijnt er ook.

Met pauze wacht het script na elke functie op jou. Je typt iets en drukt op Enter:

| Wat je typt | Wat er gebeurt |
|---|---|
| Enter of `s` | volgende functie (van wat je koos) |
| `v` | vorige functie |
| `r` | deze functie nog eens |
| `i` | de inhoud weer zien en iets anders kiezen |
| `q` | stoppen (het spel sluit ook) |
| een getal, bv. `12` | naar die functie springen |
| iets anders | wordt bewaard als notitie bij deze functie, in `showcase-notities.md` |

Dat typen kan ook al terwijl een functie speelt. Een notitie wordt dan meteen bewaard en de
functie speelt gewoon door. Typ je `s` en Enter (of `v`, `r`, `i`, `q` of een getal), dan stopt
de functie meteen en gaat het script daarheen. Alleen wat je in zijn geheel typt telt: een S
midden in een notitie slaat dus niets over. Klik wel eerst op de terminal, anders krijgt het
spel je toetsen.

Zonder inhoud meteen beginnen bij een bepaalde functie: `python tools/showcase.py --vanaf 30`.
Alleen een stukje: `python tools/showcase.py --vanaf 30 --tot 34`.

Het spel draait in de map `run-showcase`, los van je eigen werelden. Je hoeft er niets in te
doen, maar je mag wel rondkijken. Een nieuwe functie gebouwd? Zet hem in
`client/dev/ShowcaseFeatures.java` (onder het juiste kopje `// ----- Naam`), dan zit hij in de
showcase en staat hij bij NIEUW.

---

## 8. Zelf verder bouwen

- **Getallen aanpassen** (sterker/zwakker): gewoon in `config/imttech.toml` (geen build nodig), of
  de standaardwaarden in `config/ImtConfig.java`, dan `gradlew build`.
- **Textures**: `python tools/generate_textures.py` maakt ze allemaal opnieuw. Teken je liever
  zelf? Teken dan over het bestand heen en draai het script niet meer.
- **Blokmodellen**: `python tools/generate_block_models.py` maakt de 3D-modellen van het
  zonnepaneel en de warmtegenerator (een lijstje doosjes per model).
- **Wapenmodellen**: `python tools/generate_weapon_models.py` (granaten, lasergeweren en hun onderdelen) en
  `python tools/generate_gun_models.py` (de Glock, munitie, holster, pouches, de banken). Hoe een los onderdeel in zijn
  vakje staat rekent `tools/model_display.py` uit; `python tools/preview_item_models.py --out preview.png "laser_*"`
  laat de iconen zien zonder het spel te starten. De Glock, zijn magazijn en de munitie zijn sinds hoofdstuk 74
  OBJ-modellen: het model zelf staat in `tools/glock19_model.py` (de maten van de foto, de vormen, de kleuren), de
  bouwdoos in `tools/gunmesh.py`, en `python tools/preview_obj.py --out glock.png models/item/glock_19.json` tekent
  het vanuit zes hoeken zonder het spel te starten (`--views left,top,fp`, of `--crop` om in te zoomen).
- **De toren verbouwen**: `python tools/generate_structure.py`, of bouw hem in het spel met een
  structuurblok en sla hem op als `imttech:dla_tower`.
- **Het satellietwrak verbouwen**: in de bouwwereld (`python tools/bouwwereld.py`, `/bw save crashed_satellite`), of in het spel opslaan
  als `imttech:crashed_satellite`).
- **Komen de structuren echt in de wereld?** `gradlew runStructureCheck` start een server met
  een gewone wereld (in `run-structures`), zoekt de dichtstbijzijnde DLA Tower, het
  dichtstbijzijnde satellietwrak en de dichtstbijzijnde DLA-bunker, en schrijft in het log
  (`[structures]`) waar ze liggen, waar de kisten staan,
  hoeveel soldaten en torentjes er in de bunker staan en hoe je er met `/tp` komt. Daarna stopt
  hij vanzelf. Wil je een andere wereld, gooi dan `run-structures/world` weg.
- **De bunker verbouwen**: `python tools/generate_bunker.py`.
- **Tests**: `gradlew runGameTestServer` — 445 tests over de toren en zijn kluis, het
  satellietwrak, de DLA-bunker, de drones en het arsenaal, zelf vliegen en landen, de satelliet, navigatie,
  spion, de bril, het laadstation, de rayshields, de relais, de holotafel, het harnas en de
  mini-raketten, de DLA-soldaten, de torentjes, de spraakcommando's, en alles wat erna kwam
  (beveiliging, zones, de frags, barsten, servers, robots, security drones, trainingen, wapens en
  het netwerk).
  Let op: ze draaien in `run/` met jouw `run/config/imttech.toml`. Staan daar andere getallen
  dan de standaard (zoals tragere generatoren), dan kunnen tests over de toren en de bunker
  falen. Gooi dat bestand weg om terug de standaard te krijgen.
- **Screenshots van alles**: `gradlew runVisualCheck` maakt vanzelf een testwereld, fotografeert
  alle schermen, de holotafel, het harnas, een testvlucht en de satelliet, en sluit weer af. De
  plaatjes staan in `run-visual/screenshots`. Alleen een stuk ervan: `gradlew runVisualCheck
  -Ponly=satellite` (of `boot`, `holo`, `screens`, `hud`, `suit`, `flight`, `drones`,
  `laser`, `bridge`, `commands`, `illusion`, `power`, `dome`, `models`, `tower`, `crash`, `dla`,
  `rockets`, `turrets`, `menu`, `bunker`, `missile`, `padscreen`, `cabinet`, `security`, `hack`, `os`, `cameras`, `towercams`,
  `racks`, `keycards`, `logic`, `lab`, `bypass`, `light`, `network`, `camerawall`, `glock`, `gear`, `skills`,
  `laserparts`, `sling`, `armory`; meerdere met komma's). Op een ander
  schermformaat: `-Psize=1600x900`.
- **Logo**: `python tools/generate_logo.py` maakt het logo in de modlijst
  (`src/main/resources/imttech_logo.png`) en het projectplaatje voor CurseForge
  (`publish/avatar-400.png`) opnieuw, met de bril uit de textures.
- **Geluiden**: `python tools/generate_sounds.py` maakt de eigen geluiden (laser cannon,
  stuwraketten, rayshields) opnieuw. Eenmalig nodig: `pip install numpy scipy soundfile` (op deze
  pc heeft `py -3.12` ze al: `py -3.12 tools/generate_sounds.py rayshield_hum`). De geluiden van de Glock (hoofdstuk 74)
  zijn nagebouwd zoals ze in het echt ontstaan (tikken op metaal en polymeer, schuiven, galm) en vergeleken met die van
  TACZ: `py -3.12 tools/generate_sounds.py glock_fire glock_fire_2 glock_fire_3 glock_fire_far glock_slide`.

---

## 9. Publiceren en licentie

- **Publiceren op CurseForge**: alles wat je nodig hebt (beschrijving, samenvatting, changelog,
  projectplaatje en een stappenplan) staat in de map `publish/`. Begin bij
  `publish/HOE-PUBLICEREN.md`.
- **Licentie**: **All Rights Reserved** (zie `LICENSE`; van 17 oktober tot 11 november was het
  MIT): alle rechten blijven bij jou. Spelers kunnen de mod van jouw CurseForge-pagina halen en
  spelen, maar niemand mag hem kopiëren, aanpassen of zelf verspreiden zonder jouw schriftelijke
  toestemming. De bibliotheken van anderen die in de jar zitten (voor het Claude-brein) houden hun
  eigen licentie: zie `THIRD-PARTY-LICENSES.txt`. Beide bestanden gaan vanzelf mee in de jar.
