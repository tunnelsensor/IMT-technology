# I.M.T Technology — plan: wat NOG OPEN staat

Alles wat we besproken hebben, op één plek: wat af is, waar ik mee bezig ben, wat er nog komt,
en wat er nog open staat. Bijwerken zodra er iets verandert.

**Twee bestanden (19 december):** `plan_open.md` (dit bestand) = alles wat nog niet af is; `plan_done.md` =
alles wat afgevinkt is. Zie `PLAN.md` voor de regels. Hoofdstuknummers lopen door over beide bestanden.

Afspraken die overal gelden:

- **Eén functie tegelijk**, en committen zodra hij werkt.
- **Alles in het spel is Engels.** Commentaar in de code en documenten zoals dit mogen
  Nederlands zijn; die zie je niet in het spel.
- Blijft op **Minecraft 1.21.1 + NeoForge**, alleen **Windows**, voorlopig **privé**.
- Moet vooral **werken**, maar uitleg mag altijd.
- Je speelt zelf, maar het moet **met vrienden op een server** kunnen: iedereen heeft zijn
  eigen bril, arsenaal en spraakcommando's.
- I.M.T mag **overpowered** zijn; de moeilijkheid zit in het verkrijgen ervan.
- **Eigen namen** (17 oktober): de mod heet **I.M.T Technology** (mod-id `imttech`), de bril
  **I.M.T** ("I Am Tunnelsensor"); de toren, de bunker en de satelliet zijn van **Biebia's
  Industries**, en spullen heten naar wat ze zijn (Computer Chip, Power Cable, Drone, Hacking
  Laptop, Rocket Turret, Tech Chestplate, Security OS). Niets meer van Stark of E.D.I.T.H.
  Ronde 2 (17 oktober): de vijanden heten **Raven** (was Hydra), de repulsor is de **laser
  cannon**, de AI van de toren heet **BiTech** (Biebia Technologie), en de training heet
  **Rookie squad** met als voorbeeldnaam **Bootcamp**. Rayshield, de robotstijlen en de Ion
  Blaster blijven zo (jouw keuze).

**Stand van zaken:** 751 automatische tests (`gradlew runGameTestServer`). Met de standaardwaarden uit
de code allemaal groen; met jouw tragere waarden in `run/config/imttech.toml` (zonnepaneel 0.3, warmte 0.7
per tick) 3 rood (zie hoofdstuk 14, stap 2). Voor de release blijven de standaardwaarden uit de code
(jouw keuze, 17 oktober).
**Publiceren:** klaar voor CurseForge (17 oktober), onder **All Rights Reserved** (sinds 11 november, daarvoor
MIT): de beschrijving, het logo, de changelog en een stappenplan staan in `publish/` (begin bij
`publish/HOE-PUBLICEREN.md`).
Alles zelf bekijken: `python tools/showcase.py` laat alle 139 functies één voor één zien (of een
stukje: `--vanaf 30 --tot 34`), met een
pauze tussen elke functie om notities te maken (zie LEESMIJ.md, hoofdstuk 7).
Wat je moet *zien*, controleer ik met `gradlew runVisualCheck`: het spel start zelf, bouwt een
testwereld, maakt screenshots van alles en sluit weer af. De plaatjes staan in
`run-visual/screenshots`. Er gaat dan even een Minecraft-venster open; laat dat met rust.
Alleen een stuk fotograferen kan ook: `gradlew runVisualCheck -Ponly=satellite` (of `laser`,
`commands`, `holo`, `screens`, ...).

---

## Nog te doen, in deze volgorde

### 39. Apparaten op hun naam, zonder redstone (29 oktober)

Jouw wens: "Ik wil dat alles vanaf nu niet meer met redstone wordt geschakeld maar allemaal met stroom: als het stroom
heeft gaat het aan, zonder stroom uit, voor de rayshield en de raybridge" en "behoud hoe relays nu werken, zorg dat elke
device een eigen naam krijgt die je kunt on/off/pulse/toggle net zoals een relay ... je kunt de poort dan toggelen via
bijvoorbeeld on("poort1"), poort1 is dan de naam die je in de GUI van de rayshield hebt ingesteld. De relays gebruik je dus
enkel nog voor redstone, de security dingen van de mod doe je via script, voice, enzovoort."

- [ ] **3. LEESMIJ, showcase en screenshots** (Rayshield, Laserbrug, Torentjes, Redstone-relais: "relais zijn alleen
      voor redstone").

### 43. De taal: soorten, parameters en global scripts (4 november)

Hoofdstukken 43 tot en met 51 komen uit één lijst ideeën van 4 november (negen onderwerpen, één vragenronde, daarna
alles bouwen). Jouw wens voor de taal: "variabelen: string, int, bool, hierdoor kun je vb baseLockdown = true dan kun je
met een if kijken of een keycard reader mag werken als base in lockdown is; parameters naar functies: OpenDeur("box")
opent de deur box maar logt en accepteert ook ineens; global functions: een optie in het script dat het global is, dan
mogen er enkel functies in staan maar kun je die overal gebruiken, vb ActivateAlarm()".

**Jouw antwoorden**: soorten **zoals in Python** (`lockdown: bool = false`, `def open_door(door: string):`); gedeelde
namen leven **in een global script**; een script is global door het **woord `global`** op de eerste regel, en er mogen
**meerdere** global scripts zijn.

**Mijn invulling** (zeg het als je het anders wil): vier soorten, `int` (heel getal, rondt af naar beneden zoals in C++),
`float`, `string` en `bool`; zonder soort-woord raadt de taal de soort zoals vroeger. Een parameter zonder soort-woord
neemt elke waarde. Een apparaat mag voortaan ook code zijn (`pulse(door, 3)`, `on("Lamp " + i)`); `on(Lamp)` zonder
waarde krijgt de tip om aanhalingstekens te zetten. Gedeelde namen blijven bewaard met de kern (ook na een herstart en
na opnieuw bewaren; een nieuwe naam of een andere soort begint opnieuw bij zijn eerste waarde). Een gewoon diagram mag
een gedeelde naam of global def niet zelf nog eens maken (Check zegt in welk script hij al staat). Een def uit een global
script die `accept()` gebruikt, werkt nog steeds alleen onder een lezer of paneel; een robot- of droneprogramma mag een
global def gebruiken als er niets in staat dat alleen de server kan, en leest en schrijft gedeelde namen via zijn
verbinding met de kern. De app Logic toont de gedeelde namen met hun waarde van nu in Help (GLOBAL SCRIPTS), heeft
**+ > Global script**, een oranje **G** in de lijst, en in de blokjes een vinkje **global script** bovenaan het palet,
een vak **Type** bij SET en AT START, een vak **Parameters** bij DEF, een vak **Values** bij use def, en bij een apparaat
een schakelaar **[as code]**.

- [ ] **5. LEESMIJ, showcase en screenshots** — LEESMIJ.md "De server" heeft de stukken Soorten, Parameters en Global
      scripts. Showcase en screenshots: zie de afronding onderaan hoofdstuk 51.

### 44. De Block Reinforcer (4 november)

Jouw wens: "block reinforcer zodat je base mooi is en ook sterk voor c4".

**Jouw antwoorden**: een **handgereedschap** per blok (sluipen + klik doet de hele muur), een versteviging is **zo sterk
als obsidiaan**, en je ziet het alleen **met de bril en het gereedschap in je hand** (een dun randje).

**Mijn invulling** (zeg het als je het anders wil): de **Block Reinforcer** (drie ijzer, een obsidiaan, een computerchip)
verbruikt per blok één **Reinforcement Plate** (twee ijzer en een obsidiaan = vier platen); sluipen verstevigt alle
aaneengesloten blokken van dezelfde soort, tot `[breach] reinforcerWall` (64), zolang je platen hebt; alleen waar je
mag bouwen (zone); alles wat te breken is behalve bedrock, lucht en vloeistof. Een verstevigd blok telt minstens
`[breach] reinforced` (20) breekpunten; barsten en plamuurbeurten tellen gewoon mee; een ander blok op die plek is de
versteviging kwijt (zelfde regel als barsten, via `CrackData`). De server stuurt wie het gereedschap vasthoudt elke
seconde de verstevigde blokken binnen 24 blokken; de bril tekent er een staalblauw randje om (`ReinforcedRenderer`).
Allebei in de tab Security, na de Zone Marker.

- [ ] **2. Showcase en screenshots** — showcase **"Block Reinforcer"** (na "Repairing cracks": twee kwartsmuurtjes,
      links verstevigd met sluipen + klik, dezelfde klap op allebei), screenshots `-Ponly=reinforce`
      (`rf01_reinforced_outline`, `rf02_same_blast_left_cracks_right_breaks`). Zie de afronding onderaan hoofdstuk 51.

### 45. De Autoscan van een zone (4 november)

Jouw wens: "Autoscan zodat je makkelijk je bunker kunt scannen en protecten, doet altijd 3 blokken in de muur zodat
eventuele redstone ook wordt meegenomen; als het geen bunker is, is het moeilijker, maar probeer hier ook iets goeds voor
te zoeken."

**Jouw antwoorden**: de knop **Autoscan in de app Zone** (vanaf de kern) én **sluipen + klik met de Zone Marker** (vanaf
die kamer); een open basis krijgt **een doos om de gebouwde blokken** (alles wat geen natuur is) met 3 blokken marge.

**Mijn invulling** (zeg het als je het anders wil): met de marker is het sluipen + rechtsklik **zonder hoeken** (met hoeken
blijft dat "de doos toevoegen"); de scan vult alle kamers die open met elkaar verbonden zijn (lucht en alles zonder
botsing: een open deur, tapijt, een knop; een dichte deur houdt tegen) tot `[security] zoneScanMax` (60.000) blokken en
nooit verder dan het bereik van de kern; loopt hij weg naar buiten, dan is het een open basis en volgt hij de gebouwde
blokken vanaf het aangeklikte blok (de tag `imttech:natural` zegt wat natuur is: steen, aarde, zand, erts, bomen, ook
zandsteen en obsidiaan); de muur is `[security] zoneScanWall` (3) blokken; de kubussen komen uit een gretige verdeling
(eerst oost, dan zuid, dan omhoog) en worden samengevoegd als het er meer dan 48 zijn (de twee die samen het minste lucht
erbij nemen); een zone heeft nu hooguit **48** kubussen (was 16); nog eens scannen voegt alleen toe wat er nog niet in
zat en haalt oude kubussen weg die helemaal in een nieuwe vallen; een kubus die een andere kern in de weg zit, wordt
overgeslagen (dat zegt de melding).

- [ ] **2. Showcase en screenshots** — showcase **"Zone autoscan"** (na "Protected zones": een bunker naast de basis
      met de marker, dan de open basis met de knop), screenshots `-Ponly=zones` (`zs01_autoscan_bunker_inside`,
      `zs02_autoscan_bunker_outside`). Zie de afronding onderaan hoofdstuk 51.

### 51. Torens en bunkers uit kamers (4 november)

Jouw wens: "laat de structures kamer per kamer generen zodat elk gebouw anders is".

**Jouw antwoorden**: **de toren én de bunker**; de lobby, de kluis en het dak (toren) en de ingang en de kluis (bunker)
liggen vast; de rest een willekeurige **keuze, volgorde en aantal** (toren 5-8 verdiepingen, bunker 3-6 zalen);
ongeveer **zes nieuwe kamers** mochten erbij; het satellietwrak blijft zoals het is.

**Mijn invulling** (zeg het als je het anders wil): de klassieke scripts bouwen voortaan ook losse stukken.
`tools/generate_tower_rooms.py` laat `generate_structure.py` elke verdieping apart bouwen (de vloer op 1, de volgende
op 12, de gevel overal op inset 6, zodat ze in elke volgorde passen) en schrijft `structure/tower/`: `lobby` (41 x 13 x
55), elf tussenverdiepingen (41 x 12 x 41: lab, archive, hangar, living, security en de nieuwe gym, greenhouse, cinema,
pool, museum, server_farm) en `top` (41 x 44 x 41: de lasergang, de kluis, het penthouse, het dak en de antennes). Elke
tussenverdieping heeft dezelfde liftkoker en in de koperen zuil een kabel over de volle hoogte (stroom en netwerk); de
beveiligingsverdieping hangt haar stroomkast eraan, de lobby (torentjes, camera) en de top (de lasers en de kluis)
halen er hun stroom uit. Met vijf verdiepingen is de toren precies de klassieke 110 hoog. `TowerLayout.random` kiest
(security altijd, elke kamer hooguit één keer), `BiebiaTowerStructure` (een eigen structuursoort in plaats van de
jigsaw) stapelt de `TowerPiece`s op het oppervlak met één willekeurige draaiing. De bunker: `generate_bunker_rooms.py`
schrijft `structure/bunker/`: `entrance` (35 x 8 x 15), acht zalen van 14 diep (hall en reactor uit de klassieke bunker,
opgeschoven; nieuw armory, lab, cells, garage, mess, comms) en `vault` (15 diep); door elke zaal lopen twee kabels (het
plafond van de hoofdgang voor de lasers, de vloer voor de torentjes). `BunkerLayout.random` kiest (reactor altijd),
`BiebiaBunkerStructure` zoekt de berg zoals vroeger maar met de echte diepte, en probeert bij te weinig berg een zaal
minder; `BiebiaBunkerPiece` kreeg een parameter voor het bestand (de soldaten-markeringen werken in elke zaal). De
klassieke `biebia_tower.nbt` en `biebia_bunker.nbt` blijven (showcase, tests, een oude wereld). `furnish()` in
`generate_structure.py` is per verdieping gesplitst (de klassieke toren blijft byte voor byte gelijk).

- [ ] **3. In een echte wereld** — alleen op vlak land bekeken: `gradlew runStructureCheck` (of `/locate`) in een nieuwe
      wereld om te zien of de toren op het oppervlak komt en de bunker een berg vindt.

### 60. Bewakers zoals in Hitman (7 november)

Jouw vraag: "Ik wil guards zoals in hitman, de bewaking van de bunker die guards werken zoals hitman, ze lopen een
bepaald pad, reageren om geluid en het duurt even voor ze je zien, als ze je zien roepen ze tactis versterking, zien
ze een body roepen ze versterking. In de starktower is dit ook maar dan geprogrameert op robots en drones. Deze
programatie neem je ook over."

**Jouw antwoorden** (7 november) op mijn negen vragen:
1. **Routes**: per kamer getekend in de kamerbestanden; een soldaat zonder route staat op een post en draait zijn hoofd;
   je eigen robots schrijven hun route als een lus van goto's.
2. **Zien duurt even**: een meter die volloopt (sneller dichtbij, recht voor hem of rennend; trager ver weg of sluipend),
   halfvol = achterdochtig en komen kijken, vol = gezien. Op je bril een oogje met een pijl naar de bewaker dat volloopt,
   boven zijn hoofd een "?" en dan een "!". "Ja ook volledig wat ik wil."
3. **Geluid**: schoten, ontploffingen, blokken kapotslaan, rennen, deuren, vallen; sluipen is stil; de Glock luid, een
   laserpistool zacht; ze gaan kijken en keren terug. Een demper als Glock-onderdeel: later.
4. **Versterking roepen**, jouw eigen variant: de radio pakken duurt **één seconde**, het hele oproepen **drie**. Stop je
   hem binnen die seconde, dan gebeurt er niets. Stop je hem daarna, dan worden de anderen achterdochtig, je hoort door
   de coms "BB-2358, come in", en ze komen **langzaam** naar je toe. Roept hij het af, dan weet de hele bunker het en komt
   na tien seconden een team van drie of vier man aan de ingang binnen; hooguit twee teams per alarm; na twee minuten
   zonder contact zoeken ze nog even en gaan ze terug naar hun routes.
5. **Lichamen**: een dode soldaat blijft liggen; zijn buit zit **in het lichaam** (doorzoeken met rechtsklik).
6. **De toren**: alleen de twee bewakers met een staff-keycard blijven soldaat; de rest van de bewaking zijn guard robots
   van Biebia op docks (lobby en beveiligingsverdieping) met het programma "Tower guard", plus de drones.
7. **Nieuwe woorden**: `when heard:` (sound.x/y/z/kind), `when spotted:` (target.name/x/y/z), `when body_seen:`
   (body.x/y/z) en `robot.alert`; versterking via `order(...)` en `send(...)`, die bestaan al.
8. **Vermomming** (het pak van een soldaat aantrekken): in het plan, maar er nog niet aan beginnen.
9. **Zoeken**: twee minuten rond je laatste plek (kamers, achter deuren), dan terug naar de route; ze onthouden het: de
   volgende keer zien ze je dubbel zo snel.

Erbij: **geen** minimap en **geen** tekst "ze zoeken je" zoals in Hitman. Alleen het bewakersgedeelte.

**Mijn invulling** (alle getallen in de nieuwe config-sectie `[guards]`):
- **Vier toestanden** per soldaat: *rustig* (route of post), *achterdochtig* (iets gehoord of een halfvolle meter: hij
  gaat kijken), *zoekend* (hij is je kwijt) en *gevecht* (het bestaande RavenCombatGoal). Hij kijkt in een kegel
  (`viewAngle` 140 graden, `viewRange` 28 blokken) en niet door muren of rook. De meter: van 0 naar 100 in
  `spotSecondsNear` (1 s) als je vlak voor hem staat, tot `spotSecondsFar` (8 s) aan de rand; sluipen x0,5, rennen x1,6,
  in zijn ooghoek x0,5; zoekend ziet hij x3; na een alarm `memoryMinutes` lang x2. Uit het zicht zakt hij in
  `decaySeconds` (6). Bij `suspiciousAt` (50) wordt hij achterdochtig, bij 100 heeft hij je. Geraakt worden of een
  maat die je al heeft = meteen gevecht (zoals nu).
- **De radio**: wie je als eerste ziet terwijl zijn bunker nog geen alarm heeft, roept eerst (1 s pakken, dan 2 s
  praten; hij schiet pas daarna). Dood, geboeid of gevloerd tijdens het praten = een half gesprek: zijn maten worden
  achterdochtig en lopen langzaam naar hem toe, en spelers binnen 48 blokken horen "[Radio] BB-2358, come in" (elke
  soldaat heeft een roepnaam BB-xxxx). Afgemaakt = alarm voor de hele **site** (de bunker of toren: alle soldaten binnen
  `siteRange` 160 blokken van de ingangsmarkering), een "Contact!"-bericht, en na `backupDelaySeconds` (10) komt een
  team van `backupSize` (4) soldaten door de ingang gerend naar je laatste plek; `backupWaves` (2) teams per alarm. De
  ingang is een nieuwe markering `raven_entry` in de ingang van de bunker en de lobby van de toren (een nieuwe SavedData
  `RavenSites` onthoudt ze, ook het alarm en de teams). Zonder ingang in de buurt (een spawn egg, een oude wereld) komt er
  geen team, de rest werkt wel.
- **Zoeken**: na `lostSeconds` (10) zonder zicht gaat hij naar je laatste plek en kijkt dan `searchSeconds` (120) lang op
  willekeurige bereikbare plekken binnen 12 blokken (deuren doet hij open); daarna terug naar zijn route. Het alarm van de
  site loopt `alarmSeconds` (120) na het laatste contact af.
- **Geluid**: één plek (`raven/Noises`) waar alles wat lawaai maakt zich meldt met een straal: de Glock 48, een laser
  rifle 16, een laserpistool 12, een ontploffing 56, een flashbang 24, een blok kapotslaan 14, rennen 8 (elke zes ticks),
  een deur 8, een val van meer dan drie blokken 12. Door een muur heen telt de helft. Alleen lawaai van spelers (en
  van hun robots) telt; soldaten horen hun eigen schoten niet als "lawaai", die weten het al. Een rustige soldaat die iets
  hoort, loopt ernaartoe (gewoon tempo), kijkt vier seconden rond en gaat terug; een zoekende neemt de plek over als
  laatste plek.
- **Lichamen**: een nieuw wezen `RavenBodyEntity` met het model van de soldaat plat op de grond (zoals een gevloerde
  robot). Alles wat de soldaat zou laten vallen (zijn Raven-onderdeel, soms zijn wapen, de staff-keycard) gaat erin;
  rechtsklik opent "Search the body" (negen vakjes); sneak + rechtsklik pakt het lichaam vast en sleept het achter je
  aan (nog eens = loslaten). Na `bodyMinutes` (5) verdwijnt het en valt wat erin zat op de grond. Een geboeide soldaat
  en een gevloerde robot tellen ook als lichaam. Een bewaker die een lichaam ziet, gaat erheen en roept via de radio
  ("Man down"): hetzelfde alarm, per lichaam één keer.
- **Je eigen robots en drones**: dezelfde meter (`robot.alert` / `drone.alert`, 0-100, met de Scan en het filter van de
  Face Recognition), `when spotted:` zodra hij vol is (één keer per keer dat hij je ziet), `when heard:` bij elk geluid
  binnen zijn bereik en `when body_seen:` één keer per lichaam. Die drie whens onderbreken wat hij deed, zoals een
  opdracht, en daarna gaat hij verder. Ook boven een robot staat "?" of "!", en ook een robot staat in het oogje op je
  bril. `read(scanPin)` blijft meteen waar (oude programma's veranderen niet).
- **De toren**: de gewone soldaat op de beveiligingsverdieping gaat weg; in de lobby en op de beveiligingsverdieping komen
  Robot Docks aan de kabel, en Biebia's kern zet er (één keer, zoals bij de drones) guard robots op in de squad "Tower
  guards" met het programma **Tower guard** (patrouille langs de punten van die verdieping, `when heard` gaat kijken,
  `when spotted` meldt "contact" aan de kern en schiet, `when body_seen` meldt "man down", `when ordered("alarm")` komt
  eraan). De drones ("Tower drones") krijgen dezelfde whens erbij in "Tower patrol". Biebia's kern krijgt het diagram
  **"Security"**: `when message("contact")` en `when message("man down")` geven de squads de opdracht "alarm" met de plek.
  Daarvoor hoort een robot van niemand voortaan bij een kern van niemand (BotLink): Biebia's robots zijn verbonden met
  Biebia's kern, en na de hack met die van jou. Wie de toren hackt, krijgt de robots zoals de drones.
- **Vermomming** en **demper**: staan onderaan als open stappen, nog niet begonnen.

- [ ] **9. Vermomming** (nog niet beginnen, jouw keuze) — het pak van een dode soldaat aantrekken: bewakers zien je dan
      pas van dichtbij (of als je rent of iets vreemds doet).
- [ ] **10. Een demper** (later) — een Glock-onderdeel dat het schot zachter maakt (lawaai 48 wordt 10).

### 74. De Glock in de stijl van TACZ: een echt model, een gedetailleerd magazijn en echte geluiden (10 november)

Jouw wens: "Kijk eens naar het glock model, dit is nog niet super mooi, kijk eens hoe dat bij tacz is, die stijl van
realisme en ook de sounds wil ik. Kopieer niet letterlijk van daar maar haal daar inspiratie. Ook het glock mag is niet
super gedetailleerd, doe dat in dezelfde stijl als tacz mags (ze hebben daar geen items voor, enkel animatie)."

Wat ik bij TACZ heb bekeken (in je CurseForge-instance "Guns & Tanks", alleen gemeten en bekeken, niets gekopieerd):
hun Glock 17 is 264 kleine doosjes (142 schuin), een texture van 8 texels per pixel met vlakke donkergrijze tinten en
lichtere randjes, het magazijn 12 doosjes plus de patronen. Hun schot is een cluster harde knallen in de eerste 80 ms
met veel dreun en een galm van een seconde; hun mechanische geluiden zijn helder (2 tot 16 kHz) en kort.

- [ ] **Nog door jou te beluisteren** — ik kan geen geluid horen: ik heb de geluiden gemeten en als spectrogram
      vergeleken met die van TACZ (de verhoudingen kloppen), maar of ze echt goed klinken moet jij zeggen. Zeg welk geluid
      te dof, te schel, te luid of te lang is, dan stel ik het bij.

### 106. I.M.T minder sterk: de scan wacht langer, geen drones uit je baan in de Nether en het End, en de bril draait op je datacenter (13 november)

Jouw wens: "IMT is te OP: scan cooldown omhoog, drones kun je niet in nether of end gebruiken tenzij je met een bepaalde
drone vb escord drones naar daar gaat dan blijf het aantal drones dat je meenam voor elke ander drone actie beschikbaar,
je hebt een datacenter nodig voor de IMT glases zen data. Elke satelliet request, waypoint gebruikt wat van de server:
waypoint neemt enkel ssd en ram cpu en/of gpu als je navigeert. Ander dingen die soort van nadenken gebruikt dus altijd
cpu en of gpu en ram. Data opslag moet op een ssd. De dingen die spelers nu al in IMT glasses hebben bewaard zonder
datacenter blijven, nieuwe dingen moet dit toepassen. Voor bijvoorbeeld satelliet gebruik moet dit al toegepast worden
want dat heeft geen ssd nodig en onthoud niets."

Drie dingen, elk met een schakelaar in `config/imttech.toml`.

- [ ] **Niet gedaan**: een review door andere lezers (drie stonden klaar, maar je gebruikslimiet was op), een plaatje van
      de app Monitor met een bril die bezig is, een onderdeel in de showcase, en de teksten voor CurseForge (`publish/`).
- **Mijn invullingen** (zeg het als je het anders wilt):
  - De scan: **1 minuut**. Jij zei alleen "omhoog".
  - Welke drones meegaan: **je escorte en je zwerm** (wat om je heen vliegt), niet een vrachtdrone, een spion, een
    illusie of een verkenner. Een Drone-item daar lanceren telt ook als meenemen.
  - Wat er gebeurt als je datacenter te zwak of te druk is: het verzoek wordt **geweigerd** (zoals een wachttijd), niet
    vertraagd. Bij je diagrammen en het brein koos jij "trager"; hier vond ik weigeren duidelijker ("past er niet
    bij"), en vertragen zou elke actie een wachtrij geven. Wil je liever trager, dan pas ik dat aan.
  - Alle getallen (0,5 / 0,25 kracht, de GB's, de seconden, 250 MB per waypoint), en dat één CPU genoeg is voor gewoon
    gebruik maar niet voor alles tegelijk.
  - Wat ik wel en niet "nadenken" noem (de lijsten hierboven). Twijfelgevallen: **markeren** heeft een datacenter nodig
    maar neemt er niets van; **berichten en pings** hebben er geen nodig; het **arsenaalscherm** (Recall, Launch) ook
    niet.
  - Alleen **waypoints** tellen als bewaarde data. Je relais, je satelliet-upgrades, je arsenaal en je landingsplatforms
    niet: dat zijn dingen in de wereld, geen data van de bril.
  - Alleen **je eigen** datacenter telt, niet dat van een vriend die je vertrouwt (zoals bij het brein).
  - Een SSD die verbrandt, wist je waypoints **niet** (wel je diagrammen en keycards, zoals altijd).
  - De **satelliet** zelf heb ik niet aangeraakt: in de Nether kon hij al niet (geen open lucht), in het End wel.
    (Dat laatste klopte niet, en jij wilde hem daar ook dicht: zie hoofdstuk 107.)
  - Versie **2.10**: het is een nieuw systeem.

### 134. Lag op de server en "Connection reset" (16 november)

Jouw melding: "kun je eens uitzoeken waarom er lag is, de server meld zelf niets maar ik merk het wel in de server, ik ben ook
net gecrased en uit de game gestuurd" (met het rapport `disconnect-2026-11-16_16.17.28-client.txt`:
`java.net.SocketException: Connection reset`).

- [ ] **Gevonden, maar niet veranderd** (een keuze voor jou, of eerst meten met spark):
      - Je zone blijft geladen (hoofdstuk 120, jouw wens), ook als niemand online is: tot 256 chunks per zone, met alles
        wat erin tikt (je apparaten, maar ook dieren, dorpelingen, trechters). Met vier spelers met elk een zone is dat
        alsof er altijd vier extra spelers rondlopen. Proberen: `[security] zoneChunkLoading = false`, of
        `zoneChunkLoadingMax` lager.
      - Elke geladen kern zoekt om de 2 seconden zijn hele netwerk af (tot 8192 kabelstukjes), ook als er niets veranderde.
      - Na elke verandering aan een stroomnet (één kabelstukje, een schakelaar, een EMP) zoekt elk apparaat van de hele
        server opnieuw, niet alleen dat van dat net (één teller voor alles).
      - Camerabeeld gaat continu naar wie een camerawand in beeld heeft (10 keer per seconde, met alle wezens), en een
        verandering in een stuk wereld stuurt dat hele stuk opnieuw. `[network] cameraFeedMax` lager helpt.
      - De desktop (ook laptop en telefoon) stuurt twee keer per seconde de hele toestand van je basis (logboek, apparaten,
        camera's...), 20 tot 60 KB per seconde per open desktop.
      - De stroomstreepjes gaan naar iedereen binnen 48 blokken, ook als die ze uit heeft staan (G > Information > Power
        flow): dat weet de server niet. Daarvoor moet je spel het aan de server vertellen (een nieuw bericht, dus een nieuw
        netwerkprotocol). `[network] flowSeconds = 0` zet ze voor iedereen uit.
      - De dump pouch raapt tijdens het schieten om de 4 ticks hulzen op en stuurt dan je hele uitrusting (met de inhoud
        van je rugzak) naar jou en wie je ziet.
      - Waar de server een stuk wereld leest terwijl het nog laadt (`isLoaded` is dan al waar), wacht hij erop
        (`PowerGrid.look`, `Cables.has`, `DevicePower.payUpkeep`); een relais ver weg aanzetten laadt zijn chunk even in.
- [ ] **Wat de disconnect zelf was, weten we niet zeker**: de server stuurde geen reden mee. Twee kandidaten: (1) de server
      stopte plots (geheugen vol en gekilld door de host, of een herstart): dan staat in het paneel een herstart, "killed"
      of exit code 137, en hebben je vrienden er op hetzelfde moment ook uit gelegen; (2) een kick waarvan de reden
      verloren ging omdat er veel berichten in de wachtrij stonden: de enige kick die we tijdens een raid konden vinden, is
      die van de 32 dreigingen (opgelost). In `logs/latest.log` van de server rond 16:17:28 staat welke het was:
      "tunnelsensor lost connection: ..." met de reden, of "Exception caught in connection".
### 140. Kleine dingen uit jouw lijst van 19 november

Aanpassingen, geen nieuwe systemen. De bugs staan bij 139; de grote dingen bij 141 t/m 155.

- [ ] **Spydrone-rapport op de core**: het rapport van je spydrone komt op de core, en je kunt het daar terugkijken (hoofdstuk 155). Zoveel als je wilt, net als de logs; ze nemen MB/GB in.
      Blijft open: dit hoort bij hoofdstuk 155 (één rapportsysteem op de core, voor de training en de spydrone samen).
- [x] **Device-tab: IP en MAC overzichtelijk** (GEBOUWD 22 december): in Devices staan het private IP en het MAC-adres als eigen kolommen naast NAME, WHERE en STATUS (de tooltip is weg); het venster is 500 breed. Een apparaat zonder adres (zoals een forward van een andere kern) toont een streepje. Geen nieuwe versie (aanpassing).

### 144. Vingerscanner, oogscanner, proximity mines, en kopiëren van lezers (19 november)

Jouw lijst begon met drie woorden zonder categorie: "fingerscanner", "eye scanner", "proxymity mines". Jouw antwoorden maken er een hack-kant bij: je kunt vingerafdrukken en ogen namaken, en keycard-signalen kopiëren.

Huidige stand: het codepaneel heeft vingerafdrukken als hack-minigame (hoofdstuk 12). De basis hacking kit bestaat al.

- [ ] **Wat blijft zoals het is**: de code van het codepaneel en het doorknippen van gates (hoofdstuk 33) blijven zoals ze nu zijn.
### 152. Een browser op de core, met de tutorials (19 november)

Jouw wens: "Het help menu voor de code moet weg, ik wil een nieuw ding een browser, hier vind je al de tutorials, ... met blokken en lijnen, voor elk ding code 1 nuttig voorbeeld". Jouw antwoord: de browser staat alleen op de core, en is een leuke manier om naar How it works te gaan. How it works blijft. Elke tutorial laat zowel het blok als de lijncode zien.

Huidige stand: het Help-menu zit in de Logic-app. "How it works" (hoofdstuk 63) is de animatie-uitleg.

- [ ] **De browser staat op de security core**: je opent de tutorials vanaf de core; het Help-menu voor de code gaat weg.
- [ ] **How it works blijft**: de browser is een makkelijke weg ernaartoe.
- [ ] **Elke tutorial: blokken én lijncode**: voor elk ding één nuttig voorbeeld, in beide vormen.
- [ ] **Opslag programmeren makkelijker**: het opslagsysteem (hoofdstuk 113) vanzelfsprekender maken. Mijn invulling: eerst een voorbeeld van het hele opslagprogramma in de browser, en de blokken zo dat je ze vanzelf vindt.

### 153. JEI: de werkbanken en de Polymerizer in het receptenboek (19 november)

Jouw wens: "jei implementatie zodat als je de jei mod hebt alle worktables ook gebruikt kunnen worden om recepten op te zoeken; nu kun je in JEI niet zien hoe je polymer maakt." Jouw antwoord: JEI alleen gebruiken als het er is; het is geen verlies als het er niet is.

Huidige stand: er is geen JEI-koppeling. JEI komt in het plan alleen voor als inventaris-scherm (hoofdstuk 63).

- [ ] **Optionele JEI-koppeling**: werkt alleen als JEI er is; zonder JEI werkt de mod zoals nu.
- [ ] **De werkbanken in JEI**: Gunsmith Table (hoofdstuk 78), Reloading Bench (79), Laser Workbench (55), Suit Workbench (62) en Armor Workbench (111).
- [ ] **De machines in JEI**: de Polymerizer (hoofdstuk 85), de Crusher en de Electric Furnace (87).

### 154. Training: remote starten vanaf je laptop, met drie oefeningen, een rapport, en de endgoal van de speler (20 november)

Jouw antwoorden: het startblok veroorzaakte het probleem: staat het in je basis, dan kun je niet buiten beginnen. Daarom start je de training remote vanaf je laptop, ook van buiten. Er zijn drie oefeningen:
1. **Een trainingsruimte zoals in Star Wars**: die bouwt de speler zelf. Ik hoef daar alleen het wavesysteem voor te doen (zie hieronder).
2. **Een pentest om in te breken**: een basis testen, en proberen erin te komen.
3. **Uitbreken**: je zit vast en probeert eruit te komen.

Na de oefening krijg je een **rapport**. Dat rapport wordt opgeslagen op de core/server en neemt MB's in; je kunt het later terugkijken (hoofdstuk 155).

Jouw woorden over de blokken: "de blocken voor staren en stoppen van training mogen weg, de end goal ook". Jouw woorden over de script-acties: "End game moet aan elkaar in script dus het word endGame en raportLog", en "Make report moet niet want dat gebeurt vanzelf bij het eindigen van de game". Jouw woorden over het eind: "Spelers worden nooit terug gezet en krijgen geen eindscerm dat is enkel in het rapport".

Huidige stand: training zoals Rookie squad (hoofdstuk 26) en de inbraak- en uitbraakoefening (hoofdstuk 27). Het eindblok (`TrainingEndBlock`) en het start- en stopblok gaan weg. Het eindscherm van de training (`TrainingEndScreen`) verdwijnt ook. Het wavesysteem bestaat al: de trainingsmodus "Waves" met de squads "Wave 1" (zie `TrainingGameTests`). De twee nieuwe script-acties bestaan nog niet.

- [ ] **Blokken voor start, stop en de end goal weg**: die verdwijnen uit de training, inclusief het eindblok (`TrainingEndBlock`).
- [ ] **Twee nieuwe script-acties**: `endGame()` (beëindigt de game en de training) en `raportLog("tekst")` (zet extra tekst in het rapport). Ze werken alleen als er een game actief is. Er is geen `make report`: het rapport komt vanzelf als een game eindigt. De endgoal van de speler is een netwerkknop (bijvoorbeeld "endgoal") met in zijn script `when button("endgoal"):`, en daarin `endGame()`.
- [ ] **Geen terugzetten en geen eindscherm**: spelers worden nooit teruggezet en krijgen geen eindscherm. Het einde staat alleen in het rapport.
- [ ] **Wat in het rapport staat**: de tijd, hoeveel er geraakt is, en of de oefening gehaald is (jouw "goed rapport"), plus wat je met `raportLog` toevoegt.
- [ ] **Wavesysteem blijft zoals het is**: de trainingsmodus "Waves" (squads "Wave 1", aanzetten met `activate("Wave 1")`, `when squad_down("Wave 1")`) blijft configureerbaar en werkt zoals nu.
- [ ] **Oefening 1: trainingsruimte zoals in Star Wars**: de speler bouwt die zelf; ik doe alleen het wavesysteem (hierboven).
- [ ] **Oefening 2: pentest, inbreken**: een basis testen, en proberen erin te komen.
- [ ] **Oefening 3: uitbreken**: je zit vast en probeert eruit te komen.
- [ ] **Rapport na elke oefening**: het rapport staat op de core/server, neemt MB's in, en je kunt het later terugkijken (hoofdstuk 155).

Vragen (de vragen uit mijn lijst, met jouw antwoorden):
### 155. Rapporten op de core: training en spydrone, opslag in MB, en terugkijken (19 november)

Jouw wensen: "dit raport word opgeslagen op de core/server en neemt MB's in je kunt dus raporten terug kijken" (training), en "Kun je ook zorgen dat het spydrone raport op de core komt en je dat kunt herbekijken" (spydrone). Jouw antwoord op de hoeveelheid: "je kunt zoveel spydrone raporten op je core/server zettten als je wilt net zoals de logs enzo ze nemen gewoon meer MB / GB in". Het zijn dezelfde rapporten, dus één systeem.

Huidige stand: het spydrone-rapport bestaat (hoofdstuk 129), maar het wordt niet op de core opgeslagen. De training heeft nog geen rapport.

- [ ] **Eén rapportsysteem op de core**: training-rapporten en spydrone-rapporten worden op de core of de server opgeslagen.
- [ ] **Automatisch**: het rapport wordt gemaakt als een game eindigt, ook als dat met `endGame()` gebeurt. Je hoeft er niets voor te doen; er is geen `make report`.
- [ ] **Geen limiet op het aantal**: zoveel rapporten als je wilt, net als de logs. Elk rapport neemt MB's of GB in.
- [ ] **Terugkijken**: je opent een rapport later weer. Mijn invulling: een lijst met datum en tijd, in dezelfde notatie als de logs (bijvoorbeeld `19/11/26 - 22:18`).
- [ ] **Spydrone-rapporten op de core**: het spydrone-rapport komt op de core, en je kunt het daar herbekijken.
- [ ] **Extra tekst met `raportLog("tekst")`**: zet iets extra in het rapport (zie hoofdstuk 154).

### 156. Lag in je basis (20 november)

Jouw melding: "In mijn base is er veel lag, ik denk dat dat komt door de chunkload, kun je dit nakijken en als dat zo is het verhelpen."

Gemeten, niet geraden: een opname van 60 seconden van je eigen spel (Java Flight Recorder, bijna zonder belasting), terwijl je op de server in je basis was. Het chunk-laden (hoofdstuk 120) draait alleen op de server en komt in je spel niet voor; de server zelf kon ik niet meten (die staat bij je host). Wat er in je spel gebeurde: de Render thread (die elk beeld tekent) was gemiddeld voor 66 % bezig, met pieken van 88 %. Van het tekenwerk van de mod ging:
- **64,5 %** naar de geverfde omtrek rond vastgezette wapens op de Pegboards (hoofdstuk 71 en 95): 31 % in je eigen beeld en 33 % in de camerabeelden die de borden zien. Elke omtrek tekende het hele wapen negen keer (een masker en acht keer een randje opgeschoven), elk beeld, via een trage weg die Sodium niet kan versnellen;
- **10 %** naar de zone-rand, ook de tegels achter je;
- **3,5 %** naar de wapens zelf.

- [ ] **De server**: is er daarna nog lag van het soort "je wordt teruggezet, blokken komen terug", dan is het de server. Typ `/neoforge tps` (meer dan 50 ms per tick = de server loopt achter). Om het chunk-laden uit te sluiten: zet op de server `zoneChunkLoading = false` (onder `[security]` in `imttech.toml` van de server) en kijk of het verschil maakt.

Mijn invullingen (zeg het als je iets anders wil): het chunk-laden heb ik niet veranderd, want in je spel kwam het niet voor en de server kon ik niet meten; de omtrek ontbreekt in camerabeelden; geen nieuwe versie (het is een fix).

### 157. De Hacking Laptop in een zone (21 november)

Jouw melding: "Omdat je niet kunt bouwen in een zone kun je ook geen laptop gebruiken om te hacken kun je dat fixen"

Wat er misging: met de laptop op een kern klikken zet hem opengeklapt bovenop die kern. NeoForge meldt elk blok dat een item zo verandert als "een blok plaatsen" (het plaats-event), en in een zone draaide `Zones.onPlace` dat voor een vreemde meteen terug ("Protected zone"). De tests van de hack zetten de laptop rechtstreeks neer (`TowerHack.placeLaptop`), niet met een klik met het item, en zagen het daarom niet. Inloggen op afstand (IP en wachtwoord) had er geen last van.

- [ ] **Nog te doen in het spel**: zet de nieuwe jar op de server (de zone kijkt alleen op de server; wie nog de vorige jar heeft, kan gewoon verbinden) en hack de kern.

Mijn invullingen (zeg het als je iets anders wil): iedereen mag een laptop van een kern in een zone halen, ook een andere vreemde (en een RC Car namens iemand), net als een Remote Frag; de eigenaar kon dat al. Geen nieuwe versie (het is een fix), protocol blijft 54.

### 158. Eén netwerk per kern, IP forwarding en de Interdimensional Transmitter (21 november)

Jouw wens: "zorg dat je IP forwarding kunt instellen, vanaf nu moet alles bij 1 netwerk horen, ben je niet verbonden met dat netwerk dan heb je die dingen niet: een relay van een van jou cores maar niet de core waarmee je bril verbonden is kun je niet aan, je moet in je core kunnen instellen per relay, lasergate... dat die moet geforward worden naar een ander ip, dit is een nieuwe app op de seccore namelijk forward. Hier geef je dan per device een IP en PASSWORD in om het te forwarden naar een andere core. Dit betekend dus ook dat je bijvoorbeeld een core in de overworld hebt en die iets laat triggeren via een forward naar de end."

Jouw antwoorden (21 november):
- Waar de namen en groepen staan: **op de kern** (één lijst per netwerk). Wie zijn bril met het wachtwoord verbindt, ziet en schakelt alles van dat netwerk.
- Wat je kunt forwarden: alles wat op een netwerk kan (wat je schakelt, torentjes en camera's, speakers, en de ingangen), en "ik wil ook nog een nieuwe block die power gebruik (veel) een interdimentietrasmitter of zo iets. Deze block heb je nodig om te kunnen forwarden tussen dimensies".
- Hoe lang: "Het blijft werken zoal het IP en Wachwoord juist blijven, dus als je iets hackt is het slim op IP en wachtwoord te veranderen (ip kun je nog niet verander kun je dat fixen)".
- De transmitter is nodig **aan beide kanten**.
- Keycards: "Ik wil dat een keycard gewoon een unique id heeft (deze ziet een speler niet is enkel belangrijk voor de mod) deze unique id is verbonden aan een core en zo onthoud de keycard voor welke core hij is, het ip adres hoef hij dus niet te weten en kan dus ook veranderen".
- De bril: "Ook de bril heeft hem nodig".

- [ ] **Nog te zien in het spel**: je spel stond open, dus geen screenshots. Zet de nieuwe jar op de server en bij jou (protocol 56). Verbind je bril met je kern en kijk of je relais en groepen er nog staan (ze verhuizen bij het inloggen). Probeer Forward met een tweede kern, en een transmitter met een kern in de Nether.

Mijn invullingen (zeg het als je iets anders wil):
- De forwards van een gehackte kern blijven staan (de nieuwe eigenaar ziet ze in Forward en kan ze stoppen).
- Een geforwarde camera uit een andere dimensie staat alleen in Devices, zonder beeld; draaien en hernoemen doe je op zijn eigen kern.
- De transmitter kost 2000 FE om de twee seconden.
- Een nieuw IP gooit laptops en telefoons die op afstand binnen waren eruit.
- Keycards, RC Cars en backups gebruiken het verborgen vaste nummer, met het oude IP als terugval voor wat van vóór vandaag is.
- Hoogstens 256 apparaten per netwerk.
- Een relais omkeren kan alleen nog als je ernaast staat.
- Alleen wie namen in een netwerk mag schrijven (de eigenaar, wie hij vertrouwt, en wie zijn bril ermee verbond), zet er apparaten in, ook via een kabel. Een apparaat van een vreemde in het gebied of aan de kabel van jouw kern hoort bij geen netwerk (bij het neerzetten hoort hij dat).
- Bij het verhuizen van de oude lijsten gaat de naam van de eigenaar van de kern voor. De groepen uit de lijst van een ander komen niet in het netwerk (alleen een groep die er al is).
- Op de kern die een forward krijgt, staat bij IN alleen wat werkt: na een nieuw wachtwoord verdwijnen de oude forwards daar (de andere kern ziet in Forward dat het wachtwoord veranderde, en stelt hem opnieuw in).
- Nieuwe versie 2.27 (een nieuw systeem en een nieuw blok; 2.26 is hoofdstuk 160), protocol 56.

Open vragen:
- [ ] Moet een vriend die het wachtwoord kent ook groepen kunnen maken en apparaten hernoemen vanuit zijn bril? Nu kan dat (iedereen op het netwerk), groepen maken alleen op de desktop van de kern.
- [ ] Moet een speler die zijn bril met de kern van een ander verbond, ook zien wat die kern van anderen binnenkrijgt (geforwarde apparaten)? Nu wel.

### 159. Reinforcement plates blijven bij hun blok (21 november)

Jouw wens: "Zorg dat reinforcemnt plates blijven op blokken die verplaatsen, denk maar een piston, stickypiston, blokken die je voor een piston door gebruikt... als je een reinforce block hakt moet die ook reinforce blijven"

Wat er misging: een versteviging (hoofdstuk 44) staat per plek in de wereld (`CrackData`), en was weg zodra er op die plek even iets anders stond. Een zuiger maakt van alles wat hij duwt of trekt twee ticks lang een "bewegend blok", en een zuiger die inschuift doet dat ook met zichzelf. Een piston door van verstevigde blokken, of een verstevigde zuiger, was zo na één keer open en dicht zijn platen kwijt. Weghakken gaf een gewoon blok, zonder plaat.

- [ ] **Nog te zien in het spel**: je spel stond open, dus geen screenshots (een tweede Minecraft-venster pakt je muis af). Zet de nieuwe jar op de server en bij jou (protocol 55), open en sluit een piston door van verstevigde blokken, en kijk met de bril en de Block Reinforcer in je hand of het staalblauwe randje meegaat. Hak een verstevigd blok weg en kijk naar de tooltip.

Mijn invullingen (zeg het als je iets anders wil):
- Valt het blok zelf er niet uit (steen geeft keien, glas zonder zijdezacht niets, verkeerd gereedschap niets, een blok met barsten een gebarsten blok), dan krijg je de Reinforcement Plate terug, en niet een verstevigd ander blok (dus gewone keien en een plaat).
- Een explosie (een frag, TNT, een creeper) maakt de plaat mee kapot: er valt dan geen verstevigd blok en geen plaat uit. Ook niet bij een zuiger waarvan de kop wegvliegt.
- Barsten en plamuurbeurten verhuizen mee met een zuiger en met vallen. Bij weghakken blijft het zoals het was: een blok met barsten geeft een gebarsten blok (en nu de plaat erbij).
- Vallende blokken doen ook mee, al noemde je ze niet ("blokken die verplaatsen").
- In creative valt er niets uit als je hakt, dus dan is de plaat weg.
- Geen nieuwe versie (het is een verbetering van iets wat er al was). Protocol 55: een item kan nu een plaat dragen, dus iedereen op de server heeft deze versie nodig.

Open vraag:
- [ ] Een blok dat vanzelf (of met gereedschap) een ánder blok wordt, verliest zijn plaat nog, zoals altijd: koper dat oxideert of dat je in de was zet, een stam die je schilt met een bijl, een ketel die volloopt, betonpoeder dat beton wordt. Moet de plaat ook daar blijven?

### 161. Geen standaard-attachments op de lasergeweren, wel alle attachments erop (27 november)

Jouw wens (showcase-notities, notitie "136. Attachments on laser guns"): "zorg dat de laser wapens nog geen attachments hebben dus bijvoorbeeld een scope". Het nummer 136 was al van de Speaker, daarom staat het hier als 161. Klein: een aanpassing, geen nieuw systeem.

Jouw verduidelijking (27 november): een lasergeweer heeft bij het maken geen attachments, en de Laser Sniper mag nog geen scope hebben. Alle attachments die in het spel zitten, mogen er wel op.

**Wat er nu is** (nagekeken in de code, nog niets veranderd):
- De Laser Sniper heeft een ingebouwde kijker van 4x met het zwarte beeld: zijn zoom is 4 (`GunType.SNIPER`), en `GunControl.scoped` maakt het zwarte beeld zonder attachment. Dat is de "scope" die je zag.
- De Sniper Scope kan er als attachment op (1x tot 10x met het scrollwiel), en de red dot en de grips ook, maar alleen op de plekken die `Attachment.fits(GunType)` toestaat: de red dot op alle vier, de Sniper Scope op de Laser Sniper, de grips op de Laser Rifle en de Laser Sniper.
- De Laser Workbench heeft twee plekken voor een attachment: SIGHT en UNDERBARREL (`LaserSlot`). De demper, de verlengbuis en de tweepoot passen er niet op.

- [ ] **Showcase, How it works en LEESMIJ**: de teksten over attachments op lasergeweren kloppen weer; de Sniper Scope is een attachment, geen ingebouwd onderdeel. De sectie "Attachments op de lasergeweren" in LEESMIJ.md wordt aangepast.
- [ ] **Protocol**: de tafel krijgt nieuwe plekken, dus iedereen op de server heeft deze versie nodig. Of het protocol omhoog gaat (nu 56), beslist de codesessie met de peer, zoals bij hoofdstuk 140.

Mijn invullingen (zeg het als je iets anders wil): de demper, de tweepoot en de verlengbuis mogen op alle vier (zoals jij zei); er gaat geen attachment mee bij het maken; geen versie-bump als het alleen een aanpassing is.

Gebouwd op 17 december in een eigen kopie (branch `feature/laser-attach-161`, geen versie-bump): de Laser Sniper zoomt niet meer zonder Sniper Scope (`GunType.SNIPER` zoom 1, `GunControl.scoped` altijd false), `Attachment.fits(GunType)` is waar voor red dot, Sniper Scope, beide grips en de tweepoot op alle vier de lasergeweren; het pistool en de shotgun kregen een (geschatte) plek voor een greep (`GunRig`). Ook af (17 december): de plekken MUZZLE en TUBE op de Laser Workbench (`LaserSlot`, achteraan), een demper dempt het schot voor bewakers (`noiseFactor`) en haalt de lichtflits weg, de verlengbuis is alleen een model. De plaatsen van demper, verlengbuis en greep (`GunRig.muzzleMount`/`tubeMount`, `underMount` van pistool en shotgun) zijn geschat en nog niet in het spel bekeken. Protocol niet verhoogd (de tafel heeft twee plekken meer: beslis dat bij het samenvoegen). Showcase- en How it works-teksten over de ingebouwde kijker niet doorgelopen.

Nog niet gebouwd, behalve de categorie (4 december): coderen deed geen andere sessie. Dit hoofdstuk is het plan daarvoor. Een eerdere poging om het in deze sessie te bouwen is teruggedraaid.

### 162. Bugs uit jouw lijst van 27 november (eerst)

Eerst de bugs, dan de kleine dingen (163) en de grote dingen (164 t/m 167). Gebouwd op 28 november (e13ad06), nagelezen en aangevuld op 1 december.

- [x] **Vervolg** (1 december, middag; jouw woorden: "alles van 162 dat je nog niet hebt gemaakt mag je maken"):
  - **Oude bunkers**: een bunker die al in je wereld stond (gebouwd vóór 1 december), mist de stukken kabel voor altijd: de kabels van een gebouw komen er alleen bij als de wereld dat stuk bouwt. Nu legt de kern van zo'n bunker ze er bij zijn eerste tick bij (`BiebiaBunkerPiece.addMissingCables`), stroom en netwerk, op precies de plek waar het nieuwe bestand ze zet (ook in een gedraaide bunker). Dat doet hij maar één keer (de kern onthoudt het): wie daarna een kabel doorknipt, ziet hem niet terugkomen. Een bunker die al klopt, verandert niet. In het logboek van de server staat hoeveel stukken erbij kwamen ("[bunker] ... missing cable pieces added"). Gevolg: in zo'n bunker gaan de torentjes en de laserwanden nu wel aan. Test: `old_bunker_gets_its_missing_cables` (een reactorstuk met die stukken weggehaald: zonder stroom, daarna weer met).
  - **De meldingen zonder stroom gezien** met `gradlew runVisualCheck -Ponly=nopower` (np01: je kern zonder generator aanklikken; np02: de stroom valt weg tijdens een hack, de terminal gaat dicht). Beide passen op één regel.
  - [ ] **Review** van wat nog niet onafhankelijk nagelezen was (het vliegen, de unload, de fixes van de ochtend en dit vervolg): niet gebeurd. Twee keer gestopt (eerst op de limiet, daarna afgebroken omdat de limiet bijna op was). Voor donderdag: een workflow met drie reviewers staat klaar (zelfde opdracht).

Mijn invullingen (zeg het als je iets anders wil): geen hack zonder stroom; een SD-kaart erin of eruit kan wel zonder stroom (dat is alleen een vakje); R zonder kiezen legt het magazijn nog in je pouch; een beveiligingstorentje met zijn eigen generator gaat uit als zijn kern geen stroom heeft (net als de drones; in de toren valt met de schakelaar "beveiliging" van de stroomkast zo ook de kluistorentjes uit, al hangen die aan de lasers); een forward stopt als de kern van het apparaat geen stroom heeft, maar een kern waarvan het stuk wereld niet geladen is, wordt daarvoor niet geladen; een training die al loopt, gaat door als de stroom wegvalt (een inbraakoefening win je dan alleen als de stroom terugkomt). Geen nieuwe versie (het zijn fixes) en geen nieuw protocol.

### 165. Alle structuren opnieuw, veel beter beveiligd (groot)

Jouw wens: "bij deze update wil ik ook een volledige rework van de structures, ze moeten veel beter beveiligd zijn kijk naar mijn bunker in de survival voor het beveiligings niveau en hoe alles er uit ziet en gebouwt is".

Voorbeeld: de bunker die jij zelf in de MC-server hebt gebouwd (de survival-wereld). Wanneer de fabel-sessie hieraan begint, vraagt die eerst om de wereld en de coördinaten van die bunker, en gebruikt die als maatstaf voor het beveiligingsniveau en de bouw (zie showcase-notities.md).

Mijn plan: eerst de bunker nakijken, daarna de structuren één voor één herontwerpen: de Biebia's Industries-toren, de bunker, de satelliet en de nieuwe End-structuur uit 164.

#### 165a. De bouwwereld: alle gebouwen in kamers, om te bewerken (3 december)

Jouw wens (3 december): "Ik wil beginnen met een full building rework. Ik wil dat jij een wereld maak die ik kan opstarten zoals ik de pythonshocase doe. Ik wil dat in deze wereld elke building die in de mod gemaak zijn staan, de buildings worden gemaakt van verschillende kamers. Daarom moet elke kamer er apart staan. Ik wil dat ik de buildings kan bewerken, zowel securitycore programmering als ook wireing van power, netwerk, poe. Ook wil ik de robotspawns met welke code ze hebben kunnen zetten. Ander dingen zoals redstonecontraptiosn ook en zo voort."

Jouw antwoorden (3 december): ik (Opus) bouw het nu, in stappen die elk af zijn ("fabel is gedaan ... we doen ... straks bij de reset verder"); jouw eigen bunker komt later ("straks zal ik je de cordinaten van de bunker geven in de wereld en kun je de bunker updaten en ook in de bouwereld zetten"); je wil nieuwe kamers kunnen maken, kamers groter of kleiner, nieuwe gebouwen, en ook het End Lab en de satelliet in kamers; je wil een testcommando dat een heel gebouw in elkaar zet, en "dat kabels tussen kamers kunnen gaan zodat je elke kamer zijn eigen wireing kun geven die wel door de hele building werkt".

Hoe het werkt (mijn ontwerp):
- `python tools/bouwwereld.py` start `gradlew runBouwwereld` (eigen map `run-bouwwereld/`). De wereld "Bouwwereld" blijft bewaard (anders dan de showcase): wat je bouwt, staat er de volgende keer nog. Creative, altijd dag, geen mobs.
- Per gebouw een straat, elke kamer op een eigen kavel met een bordje en een rand op de grond.
- De bestanden in `src/main/resources/data/imttech/structure/` zijn de waarheid. De bouwwereld leest ze daar en schrijft ze daar terug (niet via de jar), dus wat je opslaat, zit in de volgende build. De Python-generators (`generate_tower_rooms.py`, `generate_bunker_rooms.py`, `generate_end_lab.py`, `generate_crash_site.py`) draai je daarna niet meer: ze zouden je werk overschrijven.

Stappen:
- [ ] **4. Kabels tussen kamers**: vaste aansluitpunten op de naad tussen twee kamers (zoals de kabelkoker in de liftschacht van de toren), met een kleur in de bouwwereld. Een kabel die op een aansluitpunt eindigt, loopt in het echte gebouw door in de volgende kamer.
- [ ] **7. End Lab en satelliet in kamers**: beide gesneden in kamers, met eigen regels zoals de toren en de bunker.
- [ ] **8. Jouw bunker**: de coördinaten en de wereld van de server krijg ik later; dan zet ik een kopie in de bouwwereld als voorbeeld, en werk ik de bunker van Biebia bij (de rest van hoofdstuk 165).
  - **Wereld gekregen** (3 december): `temp/world`, de kern op -3393 -46 -3367 (alles ligt in regio r.-7.-7). Nagelezen met een eigen lezer van de wereldbestanden; plattegrond met legende in `temp/bunker-analyse/bunker_plan.png`. Opbouw: een verborgen zuigerdeur in de jungle (y 115-124), een rechte trap van ongeveer 165 blokken, de voorpoort met drie laserwanden na elkaar, en één lange gang met kamers. Elke kamer heeft een eigen laserpoort, een IN- en een OUT-lezer en een eigen kaartgroep (opslag, werkplaats, arsenaal; daarnaast de camerawand). Dan de beveiligde vleugel: 3-factor-toegang (auth-verzoek, auth-code, keycard), een laserbrug over een kuil, vier laserpoorten die na elkaar opengaan, de stroom- en serverruimte, en de kern achter nog een poort. Lockdown met de mastercard; alarm op scherp met drie codepanelen, aftellen via de speakers, daarna lockdown en een eigen alarmgeluid; een bericht bij elke foute poging.
  - **Jouw antwoorden** (3 december): de vaste volgorde van de 3-factor (auth, code, kaart; elke andere volgorde zet het alarm af) is bewust. De kuil onder de laserbrug is 6 diep, zonder lava of dripstone; in de rework mag daar lava of dripstone in. De melding "security room" in het programma Armory is een kopieerfoutje. Hoofdletters: in de rework schrijf ik elke naam overal hetzelfde, in de code en op het apparaat (jouw bunker heeft bijvoorbeeld "PowerRoom Gate" in de code en "Powerroom Gate" op het apparaat; de mod negeert hoofdletters, maar het hoort gelijk).
- [ ] **9. Opruimen**: de oude bestanden uit één stuk (`biebia_tower.nbt`, `biebia_bunker.nbt`) en de tests die ze gebruiken, overzetten naar de kamers (zie de les van hoofdstuk 162: de tests keken naar het verkeerde bestand).

Stap 1 en 2 gebouwd (3 december), stap 3, 5 en 6 op 4 december. Nog open: stap 4 (kabels tussen kamers: voor de nieuwe bunker niet nodig, die sluit op vaste plekken aan), 7 (End Lab en satelliet in kamers), 8 (jouw bunker als kopie in de bouwwereld) en 9 (opruimen).

**Opgelost (4 december)**: de test `BouwwereldGameTests` staat weer aan; de oorzaak van de mislukte torentest was dat een Robot Dock in de testserver bij de dichtstbijzijnde kern hoorde (zie stap 3).

#### 165b. De bunker van Biebia opnieuw, zoals jouw eigen bunker (3 december)

Jouw wens (3 december): "Nu je deze hele analyse hebt kun je de hele bestaande bunker reworken naar hoe al dit wekt. Gebruik ook cleane blockpatronen voor de grond 1 a 2 voor de muur 1 met een lage boder en een dag kleur."

Jouw antwoorden (3 december):
- Bouwen: "Dit is ik die specifiek vraag om het te doen via een script dus je heb toestemming om wat in de notitie staat eenmalig te negeren en het dus zelf te bouwen. Zorg dat ik in de bouwereld het kan edditen zorg idd ook dat stap 3,5,6 die er nog niet zijn ook gamaakt worden". Ik bouw de kamers dus één keer zelf; daarna pas je alles aan in de bouwwereld, en stap 3, 5 en 6 van 165a horen erbij.
- Ligging: "Allebei": soms in een berg zoals nu, soms ondergronds met een verborgen ingang en een lange trap.
- Blokken: "Tuff": de vloer van gepolijst tuff met banen tuff bricks, de muur van smooth stone met onderaan een rand van gepolijst deepslate, het plafond van gepolijst deepslate.
- Hacks: "Zorg dat er voor elke security een hack besataat. Zorg dus dat de auth kan gehackt worden door of het wachtwoord van een pc te raden zoals je dat bij de core doet. De ander manier is het siniaal opvangen maar dat is moeilijker en heeft ook weer een leuke minigame om dat te doen faalkas moet wel hoogliggen. Het moet een game zijn waar timing belangrijk is en als je te vroeg of te laat bent faal je. Zorg ook das een desktop en gsm te kraken zijn met de bypaskit". De nieuwe hacks krijgen eigen hoofdstukken: 172 (de auth hacken via een pc), 173 (het signaal opvangen) en 174 (de Bypass Kit op een computer en een gsm).
- Eerder die dag: de vaste volgorde van de 3-factor met alarm is bewust; in de kuil onder de laserbrug mag lava of dripstone; elke naam overal met dezelfde hoofdletters.

**Het ontwerp** (4 december, na het nalezen van de code door zes helpers; mijn invullingen staan erbij, zeg het als je iets anders wil):

- **Een nieuw gebouw naast het oude**: `imttech:raven_bunker`, met zijn kamers in `structure/raven_bunker/` (in de bouwwereld een eigen straat). De oude bunker (`biebia_bunker`, `structure/bunker/`) komt niet meer in nieuwe stukken wereld, maar blijft bestaan voor werelden waar hij half gegenereerd is (anders vallen daar stukken weg). In de bouwwereld zie je de oude kamers niet meer. Zijn naam in het spel blijft "Biebia's Industries bunker".
- **Opbouw**, van buiten naar binnen, allemaal stukken die op vaste naden aansluiten (vloer, deur en kabels op dezelfde plek):
  1. De ingang: ondergronds een verborgen luik met een zuigerdeur in de grond, of (in de bergen) een deur in een bergwand. Daarna een rechte trap van 3 breed naar beneden (stukken van 8 diep).
  2. De voorpoort: drie laserwanden na elkaar, een lezer binnen (IN) en buiten (OUT), het alarmpaneel, een speaker, camera's, en de plek waar Raven-versterking binnenkomt.
  3. De gang (3 breed, 4 hoog) in stukken van 11 lang. Aan elk stuk links en rechts een plek voor een kamer, willekeurig gekozen: opslag, werkplaats, arsenaal (pegboards), barak, kantine, en altijd de beveiligingsruimte (camerawand, de pc). Elke kamer heeft zijn eigen laserpoort, een lezer binnen en buiten, en een eigen keycardgroep.
  4. De beveiligde vleugel: de 3-factor (auth-verzoek, auth-code, keycard, in die volgorde, anders alarm), een laserbrug over een kuil van 6 diep met lava of dripstone, vier laserpoorten die na elkaar opengaan, de stroomkamer en de serverruimte, en de kern achter nog een poort, met een kluis.
- **Waarom korter dan jouw bunker**: Minecraft bouwt een gebouw alleen tot 8 chunks (ongeveer 130 blokken) van zijn startpunt. Jouw bunker is met de trap ongeveer 300 blokken lang; Biebia's bunker wordt ongeveer 150 (trap 30 tot 50 diep, gang en vleugel samen ongeveer 100).
- **Diepte**: de vloer ligt 30 tot 50 blokken onder de grond bij de ingang, nooit dieper dan y -40 (de lavazee begint op -54) en nooit in de deep dark (geen wardens, geen ancient city erdoorheen). Rondom wordt het gesteente dicht gemaakt (geen grotten die in de gang uitkomen), behalve bij de ingang (anders een heuvel).
- **Blokken** (jouw keuze "Tuff"): vloer van gepolijst tuff met banen tuff bricks, muren van smooth stone met onderaan een rand van gepolijst deepslate, plafond van gepolijst deepslate. Allemaal blokken die het spel niet als natuursteen ziet (anders groeien er ertsen en sculk in).
- **Stroom en netwerk**: generatoren en een batterij in de stroomkamer, een stroomkabel naar de kern, en vanaf de kern één PoE-net door de hele bunker tot het luik.
- **Verdedigers**: Raven-soldaten met routes, bewakers met een keycard van hun kamer (een officier met de kaart van de vleugel), bewakersrobots met een programma, torentjes, camera's. Allemaal met het spawnblok van stap 5.
- **De kern**: zijn programma's zijn Biebia's versie van de jouwe: per kamer een poort met IN en OUT, de voorpoort in drie stappen, het luik, het alarm (standaard op scherp; uitzetten met een codepaneel), de lockdown (na drie minuten vanzelf voorbij, ook na een herstart), de 3-factor, en de vleugel. Een kern van niemand hoort say() niet; daarom zegt de bunker het ook via de speakers. Valt een soldaat je aan of meldt een robot "contact", dan gaat het alarm.
- **Een hack voor elke beveiliging** (jouw antwoord): de lezers met de Bypass Kit of een gestolen kaart, de codepanelen met vingerafdrukken, de laserpoorten met draadknippen, de kern met de laptop, en de nieuwe hoofdstukken 172 tot 174: het auth-verzoek via het wachtwoord van de pc in de beveiligingsruimte (zoals bij de kern) of door het signaal op te vangen (een timingspel met veel kans op mislukken), en een computer en een gsm kraken met de Bypass Kit.
- **De kern blijft lopen** zolang er een speler in de bunker is (anders deed het luik, 150 blokken van de kern, niets).

Stappen:
- [ ] Opruimen: de oude bunker uit de bouwwereld, de tests op de nieuwe bunker.

**Tweede ronde (5 tot 11 december, versie 2.32)**, jouw feedback in 13 punten:
### 167. Multiblock sterke deuren, de vault doors (groot)

Jouw wens: "multiblock strong (vault) doors, dit is zoals dat je een 1x1 1x2 2x2 3x3 4x4... piston door zou maken maar dan makkelijker omdat redstone soms moeilijk is". Daarbij: "een vault door multiblock wil ik ook kunnen gebruiken als security, als die geen power heeft gaat die dicht als die open is verbruikt die stroom".

Antwoord (27 nov, deels): de vault door is een beveiligingsdeur. Zonder stroom gaat hij dicht als hij open staat, en een open vault door verbruikt stroom.

GEBOUWD (versie 2.43, branch feature/vault-door-167). Mijn invullingen van de twee open vragen: hij opent op zijn naam ("Vault door 1") zoals alles van I.M.T: bril, stem, desktop, en een diagram met een keycardlezer, knop of relais-groep (`on("Vault door 1")`); en alle maten van 1x1 tot en met 4x4, ook 2x3 en zo (sneak + lege hand loopt de maten langs). De deur is een motorblok naast het gat plus panelen (sterk als obsidiaan, geen buit); open kost VAULT_DOOR_UPKEEP (20) per tick, zonder stroom sluit hij zichzelf en opent hij niet; iemand in de deur = wachten met sluiten. Showcase-onderdeel erbij (18 december, niet met screenshots bekeken); nog niet: een eigen sleepgeluid. Oorspronkelijke lezing: een sterke deur die uit meerdere blokken bestaat, zonder het redstone-gedoe van een piston door. Hoort bij de verstevigde blokken (hoofdstuk 159).

### 168. Inbreken uitgelegd: een eigen categorie Breaking in in How it works (1 december)

Jouw wens (1 december): "Kun je nog beter animaties 'how it works' maken voor al de soorten manieren om in te breken. Ik wil dat je showd hoe je met frags binnen komt, hoe je met een kit binnen komt bij zowel de keycard als code als lasergate, en ook uitleggen wat elke stap van het hacken is zonder dat je direct het antwoord geeft vb een deamon is iets dat je aan de hand van zijn ps nummer override en niet zeggen je ziet daar test = deamon doe nu ps, dan zie je een nummer bij test staan. Type dan overide het nummer van test."

Jouw antwoorden (1 december): de inbraak-animaties gaan uit Security naar een eigen categorie ("Haal de inbreek animaties uit security en zet het in breaking in category"); elke manier van inbreken krijgt een animatie ("zodat iedereen makkelijker weet hoe inbreken werkt"), ook een keycard stelen, torentjes uitschakelen, de stroom eraf en inloggen met een wachtwoord; de minigames als het echte scherm; de hints in de terminal zelf blijven zoals ze zijn; het stoffen met de Bypass Kit gebeurt op het paneel in de wereld (hoofdstuk 170); de teksten van de hack zijn goed, maar Nederlandse tekst mag nergens in het spel zichtbaar zijn; de hack op de kern van een speler gebruikt zijn eigen gegevens (hoofdstuk 169). Later die dag: ook de keycardlezer kraak je in de wereld, ingezoomd, met een trigger die blijft tot de eigenaar hem repareert (hoofdstuk 171).

Een verbetering van How it works (hoofdstuk 63), geen nieuw systeem: er komt geen blok of item bij.

**Wat er nu is** (nagekeken in de code, nog niets veranderd):
- Het overzicht van How it works zet de onderwerpen per creative tab onder elkaar, met de naam van die tab als kop (`client/howto/HowToIndexScreen`, `itemGroup.imttech.<tab>`). Een eigen categorie die geen creative tab is, kan ook: hij heeft alleen een eigen naam en een vaste plek nodig.
- `bypass_kit` (bij Security) heeft drie animaties (`howto/scenes/SecurityItemScenes`): de keycardlezer en het codepaneel samen in één animatie, de laserdraden, en zakkenrollen. Elke minigame is daar één stilstaand plaatje met pijltjes (`bypass_circuit`, `bypass_prints`, `bypass_wires`, `pickpocket`): je ziet nooit hoe je hem speelt.
- `hacking_laptop` (bij Security) toont eerst inloggen met IP en wachtwoord, en dan de hack met één plaatje van de geheugendump (met één fout woord) en de pijl "Four stages: recon, breach, search, override". Wat elke stap is, staat er niet.
- `frag_grenades` (bij Weapons) blaast een blok uit een stenen muur en maakt met een tweede frag een gat; `block_reinforcer` toont een frag tegen een verstevigd blok; `remote_charges` de Remote Frag; `backpacks` (bij Equipment) een rugzak van achteren openen en het lichaam van een speler doorzoeken. Geen enkele animatie toont een echte inbraak in een basis: de zone, het alarm bij de eigenaar, de deur, de stroom.
- De minigames van de Bypass Kit en het zakkenrollen kunnen zichzelf al spelen (`autoPlay`, voor de showcase): `CircuitScreen`, `FingerprintScreen`, `WireScreen` en `PocketScreen`. Ze sturen wel berichten naar de server (een groep kiezen, opgelost, mislukt). Voor How it works moeten ze dus zonder server kunnen.
- De hack (`security/HackTerminal`) heeft vier stappen; bovenaan het scherm heten ze RECON, BREACH, SEARCH en OVERRIDE. RECON: `scan`, `logs`, `connect`. BREACH: de geheugendump, "likeness". SEARCH: `ls`, `cd`, `cat`, `ps`, nep-daemons, `security.conf`. OVERRIDE: `status`, de watchdog, de eigenaar. `help` toont in elke stap de commando's van die stap. Ook `HackScreen` kan zichzelf spelen, maar die typt de hele oplossing (de goede poort, het wachtwoord, `override` met het nummer, `disable watchdog`): precies het recept dat je niet wil. Die mag dus nooit in How it works te zien zijn.
- Een overname wist het wachtwoord en de vertrouwde spelers, zet de apparaten weer aan zoals bij een nieuwe kern, en gooit wie de desktop open had eruit; de mappen en notities blijven (`SecurityCoreBlockEntity.resetAccessForNewOwner`, `TowerHack.finish`).
- Een zone beschermt alleen zolang de kern stroom heeft (`ZoneData.Zone.active`: eigenaar, stroom en kubussen). Valt de stroom weg, dan gaat de zone uit en krijgt de eigenaar een bericht (`SecurityCoreBlockEntity.updateZonePower`). Een kabel die open ligt (niet in een volledig blok) binnen een EMP-puls geeft zolang de puls duurt geen stroom door (`Emp.cutsCable`, `PowerGrid`).
- Een EMP zet alles wat elektrisch is binnen 5 blokken 20 seconden uit: robots en drones vallen, torentjes laten hun loop zakken, camera's worden zwart, lezers en panelen doen niets (een deur gaat er niet van open). Door rook zien robots, torentjes, drones en Raven-soldaten niets, en een camera ziet grijs (de animaties `emp_grenades` en `smoke_flashbang`).
- Een Raven-soldaat schakel je van achteren uit met een zwaard: een stille worsteling van 2 seconden, zolang hij nog niet vecht of de radio gebruikt (`raven/Takedown`); handboeien gaan ook alleen van achteren om.
- Wie zijn bril op heeft en een Block Reinforcer vasthoudt, ziet de verstevigde blokken in de buurt, ook die van een ander (`Cracks.onServerTick` stuurt ze naar iedereen met het gereedschap in de hand). Het hoofdstukje in `block_reinforcer` heet "Only you see it"; dat klopt dus niet helemaal.
- Twee animaties zeggen iets anders. `frag_grenades`: "obsidian takes four frags in the same spot"; `block_reinforcer`: een verstevigd blok heeft 20 breekpunten, "three frags". Volgens `Blast` krijgt een blok 8 × (1 − afstand/3) punten. Een Remote Frag ontploft 0,55 blok van het midden van het blok waar hij tegen plakt (`RemoteChargeBlockEntity.goOff`), een sticky ongeveer even ver: dat is ongeveer 6,5 punten per frag. Twintig punten zijn dan vier frags, de kern (48 punten) acht, en steen of een ijzeren deur (6 punten) één.
- Met de waarden in de code nu (`LASER_WIRES_MIN` 10, `LASER_WIRES_MAX` 8, jouw instelling van 25 oktober) heeft elke laserpoort 8 draden. De zin "Bigger gates have more wires" in `bypass_wires` klopt dan niet.
- In aanbouw door andere sessies: 163 (het codepaneel: je typt de code op de toetsen van het paneel in de wereld; een vreemde die op een kern met een wachtwoord klikt, krijgt een wachtwoordvraag; de laptop aanvaardt ook de code van een computer) en 164 (de e-chest hack, met een eigen How it works-onderwerp).

- [ ] **Elke manier van inbreken, een eigen onderwerp** (in deze volgorde, elk één of twee animaties van 10 tot 90 seconden):
  1. *Breaking in with frags*: frags en Remote Frags door een muur of een deur (zie hieronder).
  2. *Cutting the power*: de stroom eraf, dan gaat de zone uit (zie hieronder).
  3. *Past turrets and cameras*: een EMP zet ze 20 seconden uit; door rook zien ze niets. Een EMP opent geen deur (lezers en panelen doen dan niets), en een koepel beschermt wat erin staat.
  4. *Past guards* (mijn toevoeging): buiten hun zicht blijven, een Raven-soldaat van achteren uitschakelen met een zwaard of boeien, en een flashbang tegen spelers (robots, torentjes en drones merken die niet). Zijn lichaam doorzoeken (de bewakers in de toren dragen reservekaarten).
  5. *The Bypass Kit*: de keycardlezer (in de wereld, met de trigger-knop en de Remote, 171), het codepaneel (in de wereld, 170) en de laserpoort (zie hieronder).
  6. *Stealing a keycard*: zakkenrollen, een kaart uit het lichaam van een speler halen, en van achteren uit iemands rugzak; en dan gewoon door de deur.
  7. *Logging in with a password*: ter plekke op de kern (de wachtwoordvraag van 163) of met de laptop van ver (IP en wachtwoord); het wachtwoord van één forward geeft alleen dat apparaat, de code van een computer alleen de desktop van die pc (163). Waar je een wachtwoord vandaan haalt: iemand vertelt het je, het staat in een notitie in zijn bestanden, of je vindt het met de hack (169). Een fout wachtwoord komt in het logboek, de eigenaar wordt gewaarschuwd, en na een paar pogingen moet je wachten.
  8. *Hacking a core*: de hack, twee animaties (zie hieronder).
  9. *The e-chest hack*: het onderwerp `echest_hack` van hoofdstuk 164 (`howto/scenes/CrystalScenes.echestHack`, de items `soul_crystal`, `blood_drop`, `crystal_cradle` en `focus_laser`). De sessie van 164 zet het voorlopig bij Security; wie 168 bouwt, verandert zijn tab in Breaking in.
  Komt er later een manier bij (bijvoorbeeld de open netwerkkabel van 148), dan krijgt die ook een onderwerp in Breaking in.
- [ ] **Het echte scherm, dat zichzelf speelt** (een nieuwe soort cue in How it works; jouw keuze): voor de laserpoort en het zakkenrollen. In plaats van één stilstaand plaatje schuift het echte scherm van de minigame in beeld en speelt het zichzelf, met een muispijl. De tekstballonnen komen op het moment dat er iets gebeurt (de muis volgt een draad, de NOTICED-meter loopt vol). Er gaat niets naar de server: het voorbeeld kent zijn eigen antwoord (vaste draden, een vaste zak), en het scherm krijgt het antwoord van het voorbeeld in plaats van van de server. Zoals de rest van How it works hangt alles af van de tijd: terugspoelen en naar een hoofdstukje springen werken, omdat het scherm opnieuw opgebouwd wordt uit een vast getal (de seed, waar de puzzel uit komt) en de stappen tot dat moment (zoals `HackTerminal.replay` al doet). Technisch: het scherm tekenen in een eigen beeld (offscreen) en dat als plaatje tonen. Niet voor de keycardlezer en het codepaneel (die speel je ingezoomd op het blok in de wereld, 171 en 170) en niet voor de hack (die mag je nooit opgelost zien).
- [ ] **De keycardlezer kraken** (een eigen animatie, in de wereld zoals hoofdstuk 171 het bouwt; nu zit hij samen met het paneel): een muur met een ijzeren deur en een lezer, jij met de Bypass Kit. Een nieuwe cue laat de camera inzoomen op een blok, zodat je ziet wat de kraker ziet (die cue gebruikt het codepaneel ook). Hoofdstukjes: (1) *Openmaken*: het deksel gaat open, de camera zoomt in, en je kiest welke kaart je namaakt (een groep van zijn netwerk). (2) *Het circuit*: in de lezer zit een printplaat met draden in rood, geel, blauw en groen; links CARD, rechts ACCEPT, en waar het signaal loopt, lichten lampjes op. Werk vanaf CARD naar rechts: draai het volgende stukje tot het aansluit (linksklik draait rechtsom, rechtsklik linksom). (3) *ALARM*: raakt het signaal een rood ALARM-punt, dan heb je één seconde om dat stukje weg te draaien; het voorbeeld laat dat één keer gebeuren en goed aflopen. (4) *De klok*: staat hij op nul, dan is het mislukt. (5) *De trigger-knop*: gelukt, en nu zit er een verborgen knop op de lezer; wie hem vindt (sneak + rechtsklik), laat de lezer een geldige kaart van die groep lezen, zo vaak als hij wil, en het diagram van de eigenaar beslist, zoals bij een echte kaart. (6) *De Remote*: wie een Receiver bij zich had, verbond ook RECEIVER en opent de lezer van ver weg met zijn Remote. (7) *De eigenaar*: een kaartnummer in zijn logboek dat niet in zijn Keycards-app staat, *tampered* in Devices, en een scheef deksel met vonkjes; met een Bypass Kit sluit hij de draden weer juist aan, en dan doen de knop en de Remote niets meer. (8) *Mislukt*: rood licht, het alarm met jouw naam, de eigenaar wordt gewaarschuwd, en die lezer laat je een minuut niet opnieuw proberen. Te lang voor één animatie: twee animaties (kraken, dan de trigger en het repareren).
- [ ] **Het codepaneel kraken** (een eigen animatie, in de wereld en ingezoomd zoals hoofdstuk 170 het bouwt; geen scherm): (1) *Stoffen*: de camera zoomt in op het paneel en je veegt met de kit over de echte toetsen; op de cijfers van de code komen afdrukken op het blok (dikker = dat cijfer zit er twee keer in). (2) *De volgorde*: je probeert een volgorde door op de toetsen te klikken; de kit hoort één klik per cijfer op de goede plek, en in je beeld staat hoeveel er goed staan, hoeveel volgordes nog kunnen en hoeveel pogingen je hebt. Het voorbeeld doet twee pogingen die niet goed zijn en laat zien hoe de klikken volgordes wegstrepen, en dan de goede. (3) *Gekraakt*: de kit typt de code op de toetsen, de deur gaat open, en jij kent de code vanaf nu. (4) *Mislukt*: geen pogingen meer (de lengte van de code + 2): het alarm, en het paneel een minuut op slot voor jou.
- [ ] **De laserpoort kraken** (zoals nu een eigen animatie, maar met het echte scherm): (1) *Openmaken*: rechtsklik op een emitter met de kit, ook een emitter zonder kern; binnen is het donker. (2) *Volg de draad*: alleen waar je muis is, licht de draad op. Begin bij LENS rechts en volg zijn draad terug naar een stekker links; de draden kruisen, dus blijf op dezelfde draad. De andere onderdelen zijn lokaas. (3) *Eén keer knippen*: kies de stekker en CUT. (4) *Goed*: de hele poort gaat uit en blijft uit, zonder alarm; Devices zegt *cut wires*, en alleen Repair wires (een Computer Chip) maakt hem weer. (5) *Fout*: een schok, de poort vijf minuten op slot voor iedereen, en het alarm als hij bij een kern hoort. Hoeveel draden een poort heeft, komt uit de config (nu altijd 8).
- [ ] **Een keycard stelen** (het zakkenrollen met het echte scherm dat zichzelf speelt, plus het lichaam en de rugzak): de rommel opzij slepen, een kaart eruit trekken, en de NOTICED-meter die vol loopt als je beweegt; een kaart uit het lichaam van een speler (iedereen mag het doorzoeken); van achteren in iemands rugzak grijpen (ook met de NOTICED-meter).
- [ ] **Met frags naar binnen**: een kleine basis met een zone, een torentje en een ijzeren deur met een lezer. Hoofdstukjes: (1) *Een zone houdt geen frag tegen*: in de zone van een ander kun je niet hakken of bouwen, maar een frag of een Remote Frag werkt wel. (2) *De eigenaar hoort het*: een Remote Frag in of vlak bij zijn zone geeft meteen een alarm met de plek (een rode markering FRAG!, niet wie het was), en elke klap in de zone komt in zijn logboek, met hoeveel blokken er weg zijn. Met een schaar maakt hij een Remote Frag onschadelijk. (3) *Kies je plek*: glas, hout en aarde vliegen er meteen uit, ook een paar tegelijk; steen en een ijzeren deur: het blok waar de frag tegen zit, met barsten eromheen; een verstevigd blok of obsidiaan: vier frags op dezelfde plek; de kern: acht (wat er dan met zijn zone en netwerk gebeurt, eerst nakijken; hij valt eruit met alles erin en blijft van de eigenaar). Welke muur verstevigd is, zie je met je bril op en een Block Reinforcer in je hand. Barsten blijven tot de eigenaar ze herstelt, en de volgende klap telt erbij. (4) *Een gat om door te lopen*: twee frags onder elkaar, of de deur zelf eruit (een ijzeren deur is één frag, verstevigd vier). (5) *Alles tegelijk*: een paar Remote Frags op de muur en één klik met de Frag Trigger, van ver weg; een Remote Frag in de klap gaat mee af. Alle getallen uit de config.
- [ ] **De stroom eraf**: een zone beschermt alleen zolang de kern stroom heeft. Een EMP naast een kabel die open ligt: de kabel geeft even geen stroom, de zone gaat uit (de eigenaar krijgt een bericht), de torentjes erachter ook, en zolang de puls duurt (nu 20 seconden) kun je gewoon hakken. Een generator kapotblazen werkt ook, en dan blijft de zone uit tot er weer stroom is. Met de les voor de eigenaar: kabels in de muur (een kabel in een volledig blok voelt geen EMP), en een batterij aan de kant van de kern.
- [ ] **De hack: wat elke stap is, niet wat je typt** (twee animaties in Breaking in: recon en breach, dan search en override; inloggen met IP en wachtwoord op je eigen kern blijft bij de Hacking Laptop in Security): eerst de laptop op de kern, het alarm, de torentjes die schieten, en dat je voortgang op de laptop staat (Esc, weglopen of doodgaan sluit alleen het scherm). Dan per stap één hoofdstukje met een plaatje van die stap zoals je hem aantreft, nooit opgelost, en een uitleg van het begrip.
  De regel (jouw voorbeeld): uitleggen wat iets is en waarvoor het dient ("een daemon neem je over met zijn nummer uit ps"); nooit de commando's na elkaar met de waarden van het voorbeeld ("je ziet test = daemon, typ ps, zie het nummer bij test, typ override en dat nummer"). Een pijltje op een plaatje zegt wat een soort regel betekent, nooit welke regel het antwoord is. De plaatjes maakt de rondleiding met een vast getal; voor elk plaatje typt ze `clear`, zodat de stap ervoor (met zijn antwoord) niet meer in beeld staat. Het plaatje van de geheugendump dat er nu is (één fout woord, twee woorden nog mogelijk), mag blijven.
  De teksten (goedgekeurd op 1 december; in het spel alleen Engels, nergens een Nederlandse vertaling; lange teksten in twee ballonnen):
  1. *Recon*: "Every computer has numbered doors: *ports*. A *scan* lists them, but the firewall makes them all look closed. Its *log* remembers which door it let through, and which rule was taken back."
  2. *Breach*: "A *memory dump* hides words between the junk; one is the password. A wrong word still helps: it shows which letters are in the right place, and words that can't be it get crossed out."
  3. *Search*: "The security is a *daemon*: a program running in the background. *ps* lists every program with its number, its *PID*." En dan: "Some names only sound like security: decoys. The system's own config knows which one is real."
  4. *Override*: "You don't take over a daemon by its name: you *override* it by its number from *ps*." En dan: "A *watchdog* puts the old owner back as soon as anything changes: while it watches, nobody can become the owner."
  5. *Yours*: "Now the security takes orders from you: the core is yours."
  Mijn toevoeging, één keer bij de eerste stap: "Stuck? Type *help*: it lists the commands of the step you're in."
- [ ] **Getallen uit de config, één formule**: elk getal in de ballonnen komt uit de config (zoals nu), en hoeveel frags een blok kost, wordt uitgerekend met dezelfde formule als `Blast` (één hulpje), zodat de animatie en het spel hetzelfde zeggen. Een test blaast een verstevigd blok op met zoveel frags en kijkt dat het dan weg is (en met één minder nog niet). Daarmee kloppen ook `frag_grenades` en `block_reinforcer` weer; het hoofdstukje "Only you see it" krijgt een titel en tekst die kloppen (iedereen met bril en Reinforcer ziet het), en "Bigger gates have more wires" volgt de config.
- [ ] **Plaatjes, rondleiding en tests**: nieuwe plaatjes (de stappen van de hack) via `-Ponly=howtopics` met een vast getal (`HowToTour.sameEveryTime`), anders wijzen de pijltjes ernaast; nakijken met `gradlew runVisualCheck -Ponly=howtoall,howto:<id>`; de test `how_it_works_scenes_are_sound` (elke tekst minstens 30 ticks, een animatie 10 tot 90 seconden: een lang onderwerp wordt twee animaties). Een test kijkt dat elk onderwerp in Breaking in zijn categorie heeft en dat het overzicht die kop direct na Security toont.
- [ ] **LEESMIJ en showcase**: de sectie "Inbreken" in LEESMIJ.md en de showcase-functie "Hacking and pickpocketing" kloppen met de nieuwe uitleg.

Mijn invullingen (zeg het als je iets anders wil): Breaking in staat direct na Security; ik zette "Past guards" erbij (bewakers horen bij inbreken in de toren en de bunker); de Hacking Laptop als je eigen desktop van overal blijft bij Security, de granaten als wapen bij Weapons en de rugzakken bij Equipment; bij de minigames mag het voorbeeld de puzzel helemaal oplossen, want elke puzzel is elke keer anders; bij de hack nooit, want daar is de weg elke keer dezelfde (alleen de namen en de getallen verschillen), en een opgelost voorbeeld is dan precies het recept dat je niet wil. Geen versie-bump (een verbetering van How it works, geen nieuw blok of item) en geen nieuw protocol (alles gebeurt in je eigen spel).

Nagekeken: de feiten hierboven heb ik zelf in de code nagekeken. Een controle door drie agents stopte op de limiet; alleen hun eerste vondsten zitten erin (de naam BREACH, de lengte van de ballonnen, 8 draden, wat een overname nog meer wist).

Nog niet gebouwd: coderen doet een andere sessie (jouw keuze). Dit hoofdstuk is het plan daarvoor. Het codepaneel wacht op 163 en 170, de keycardlezer op 171, de wachtwoorden in de hack op 169.

**Gebouwen op de goede hoogte en minder vaak (12 december, geen nieuwe versie)**: de toren nam de hoogte van het oppervlak niet over en stond op y=0 (onder de grond); nu zoekt hij een vlakke plek (vijf hoogtes, hoogstens `towerMaxSlope` blokken verschil, geen water, tot 8 plekken in de buurt) en staat zijn voet op de laagste grond. Hoe vaak komt uit de config (`[worldgen]`, standaard 10 per 5000 x 5000 voor toren, bunker, satelliet en End Lab) via een eigen plaatsing `imttech:config_spread` (een RandomSpreadStructurePlacement die het getal bij elke vraag leest; `/locate` werkt gewoon). Nagekeken in een gewone wereld (zaadje 165): de toren stond op de grond. De bunker en het End Lab controleerden de grond al; het satellietwrak is een wrak en mag half in de grond.

### 170. De Bypass Kit op een codepaneel: stoffen op het paneel in de wereld (1 december)

Jouw antwoord (1 december, een vraag van 168): het stoffen met de Bypass Kit gebeurt "Op het paneel in de wereld". Sinds 163 typ je een gewone code door op de toetsen van het paneel in de wereld te klikken; nu gaat ook het kraken met de kit daar, zonder scherm.

Klein: een aanpassing van de minigame van hoofdstuk 12, geen nieuw systeem. Hangt af van 163 (de toetsen van het paneel in de wereld aanklikken), dat een andere sessie nu bouwt.

**Wat er nu is** (nagekeken in de code, nog niets veranderd): `client/bypass/FingerprintScreen` is een eigen scherm met de toetsen. Met ingedrukte muisknop veeg je stof over de toetsen; op de cijfers van de code komen afdrukken (dikker = twee keer). Als alles gestoft is, typ je volgordes met die cijfers; de server zegt hoeveel cijfers op de goede plek staan (`BypassPayload` "guess"), en alleen hij kent de code. Pogingen: de lengte van de code + 2. Mislukt: het alarm en een minuut op slot voor jou. Gekraakt: de kit typt de code en je kent hem vanaf nu.

- [ ] **How it works** (168): de animatie van het codepaneel toont dit in de wereld (het blok in de scène met stof en afdrukken), niet met een scherm.
### 171. De keycardlezer kraken in de wereld, met een trigger die blijft tot de eigenaar hem repareert (1 december)

Jouw wens (1 december): "Kun je ook de keycard hack minigame anders doen zodat je de game fysiek speel zoals de codepanel en dat je door wat kabels te verbinen zoals nu toegang krijgt tot een trigger zodat je die reader meerdere keren kunt triggeren zonder opnieuw te moeten hacken, dit kan de owner fixen door de minigame te spelen en de kabels weer "juist" aan te sluiten zodat de trigger knop niet meer werkt."

Jouw antwoorden (1 december):
- Het circuit: "Een hologram is goed maar maak het dan realichtis dus met kleuren rood, geel, blauw, groen en niet hologram steil, zorg dat het niet buiten het paneel gaat maar dat je camera wel inzoemt dus dat alles groter is, het is dus nog een soort GUI maar de ander spelers rond om rond zien de gebeurtenissen live op de blok maar zelf natuurlijk niet ingezoemt."
- De trigger: "Allebij je krijgt een knop op de reader en als je een remote hebt gemaakt kan je die ook koppelen maar dat is nog net iets moeilijker want dan moet je een reciever aan de kabels bijhangen." De knop kan iedereen gebruiken die hem vindt. De Remote en de Receiver: "Ja, zo" (zoals hieronder).
- De eigenaar merkt het in zijn logboek, in Devices en aan de lezer zelf.
- Repareren kost de eigenaar een Bypass Kit.
- Het codepaneel van 170 zoomt net zo in ("Ja, net zo").

Groot: twee nieuwe items, een nieuwe manier van spelen (ingezoomd op het blok), en een lezer die gekraakt blijft. Een vervolg op de Bypass Kit van hoofdstuk 12 (de groepen sinds hoofdstuk 32).

**Wat er nu is** (nagekeken in de code, nog niets veranderd):
- `client/bypass/CircuitScreen` en `bypass/CircuitPuzzle`: een eigen scherm. Eerst kies je een groep, dan draai je stukjes (linksklik rechtsom, rechtsklik linksom) van CARD naar ACCEPT zonder ALARM te raken (dan heb je 1 seconde om weg te draaien), binnen 40 seconden, op een raster van 8 x 6 met 3 ALARM-punten (config [bypass]).
- Lukt het, dan leest de lezer één keer een geldige kaart van die groep (`LogicEvents.forgedKeycard`): het diagram van de eigenaar beslist, en in zijn logboek staat een kaartnummer dat niet in zijn Keycards-app staat (sinds 115 zonder naam). Daarna is het voorbij: voor de volgende keer moet je opnieuw kraken.
- Mislukt het: rood licht, het alarm "Someone is tampering with ..." (`LogicEvents.tampered`), en die lezer laat je een minuut niet opnieuw proberen.
- De Frag Trigger en de Remote Frag: je koppelt een lading door er met de trigger op te klikken (of je hebt de trigger bij je als je hem plakt); het bereik is 128 blokken (`TRIGGER_RANGE`).
- Een gekraakte laserpoort blijft uit tot Repair wires, en een weggehakte gekraakte emitter blijft gekraakt (het data component `LASER_CUT`): een voorbeeld voor een lezer die gekraakt blijft.
- Hoofdstuk 162 (sinds 1 december op master): een kern zonder stroom doet niets. Een lezer aan zo'n kern geeft geen antwoord, en een mislukte Bypass-hack geeft dan geen alarm (de lezer flitst wel rood en gaat op slot).

- [ ] **How it works** (168): de animatie van de keycardlezer toont dit (de ingezoomde lezer, de knop, de Remote met de Receiver, en het repareren), met een nieuwe cue die de camera op een blok laat inzoomen; die gebruikt het codepaneel van 170 ook.
### 176. Kleine dingen uit je showcase-notities van 18 en 19 december (grotendeels gebouwd, 19 december, versie 2.45)

Uit `showcase-notities.md`. Ik heb elke notitie tegen de code gelegd: geen enkele was al gebouwd.

- [x] **Handboeien (48): alleen je handen, op je rug** (showcase 118): de boeien zetten alleen je handen vast (je kunt niets meer vasthouden of gebruiken, lopen mag), de handen zitten op je rug (ook in het model), en een geboeide hoef je niet meer vast te houden. Nu bestaat er een "holder" (`Handcuffs.State.holder`) en wring je los als niemand je vasthoudt. Mijn voorstel: de vasthouder blijft als optie (slepen), maar is niet meer nodig; zonder holder blijft de geboeide staan waar hij is of loopt vrij, met alleen lege handen.
- [x] **Vingerscanner: een echte vingerafdruk** (147): de textures van de Fingerprint Scanner (vier standen) krijgen een echte vingerafdruk met veel kleine pixels. Alleen textures (`tools/generate_textures.py`: let op dat een volledige herschrijving ~40 PNG's overschrijft).
- [x] **Oogscanner: twee oogjes en meer detail** (147): dezelfde aanpak voor de Eye Scanner.
- [x] **Beveiligingsapparaten zonder stroom of netwerk** (147): een lezer, codepaneel, scanner, motion sensor enzovoort: zonder stroom reageert hij niet; met stroom maar zonder netwerk (geen kabel naar de core, of de core is uit) zegt hij "no server response". Een PoE-kabel telt als stroom en netwerk samen, zolang de PoE aan de core hangt die stroom heeft. Nu bestaat de melding `bypass.imttech.msg.no_server` alleen voor de Bypass Kit.
- [x] **Laser Sniper: geen scope, een iron sight** (126): de Sniper Scope zit nog op de Laser Sniper en zoemt niet in. Mijn voorstel: de Laser Sniper krijgt een gewone iron sight als vast onderdeel en de Sniper Scope past niet meer op lasergeweren (`Attachment.fits`); de Red Dot Sight blijft.
- [x] **De kabelpuzzel van de lezer (160)** (jouw antwoord van 19 december: je bedoelde het hacken van de kabels bij de lezer met de Bypass Kit, dus niet een instellingenscherm): het kabelcircuit staat in `client/bypass/ReaderCircuitRenderer` (het bord, `board(...)`) en `ReaderZoomScreen`. Twee dingen: (1) de kleuren zijn rommelig: een vast palet, één kleur per soort (kabel zonder stroom, kabel met stroom, bron, doel, defecte kabel) en geen toevallige kleuren; (2) de rand van het vakje onder de muis verdwijnt als je erover gaat (de hover-markering, regel 171 van de renderer, wordt door de kabels in dat vakje overtekend): de rand moet er juist blijven, boven op de kabels. Nog niet gebouwd.
- [x] **Filter plaatsen op de pomp en de zeef** (155): je kunt geen filter rechtsklikken (zie 178).

AFGEROND (19 december, later): de kabelpuzzel van de lezer heeft een vast palet (koper zonder stroom, geel met stroom) en de witte hover-rand wordt bovenop alles getekend; de Pomp en de zeef hebben nu een filter-reactie (mesh/zand/grind), de zeef is een bak met een mesh en de pomp heeft een draaiende schroef (blockstate `running`, `tools/generate_pump_screw.py`).

GEBOUWD (19 december, zonder jouw antwoorden: mijn voorstellen):
- **Handboeien**: de boeien vertragen niet meer (`[handcuffs] slow` staat op 1, en sprinten mag weer); je handen blijven op je rug (die pose bestond al) en je kunt nog steeds niets met je handen. Een geboeide hoef je niet vast te houden: de vasthouder is een extraatje (slepen) en zonder vasthouder loopt hij vrij.
- **Scanners**: de Fingerprint Scanner en de Eye Scanner hebben nu 32x32 plaatjes (een echte vingerafdruk met een wervel, en twee oogjes met wimpers, iris, pupil en een lichtpuntje). `tools/generate_scanner_textures_hd.py`, alleen die acht plaatjes.
- **Geen stroom of netwerk**: zonder stroom doet een lezer, paneel of scanner niets (klikje + 'No power', dat bestond al); met stroom maar zonder netwerk of draaiende server zeggen ze nu 'No server response: ...'. De bewegingssensor zwijgt in beide gevallen, zodat hij niet elke halve seconde piept.
- **Laser Sniper**: het kijker-onderdeel is vervangen door een iron sight (een korrel voorop met een lichtpunt, een ring achter). De Sniper Scope als attachment blijft apart bestaan (hoofdstuk 161). `tools/generate_weapon_models.py` schreef ook de modellen van het gasmasker en de gifgranaat opnieuw; die heb ik teruggezet.
- **Filter op de zeef**: rechtsklik met een mesh zet hem in het meshvakje (een oude komt terug in je inventaris); rechtsklik met zand of grind vult het invoervak. De pomp heeft geen filter, daar gebeurt niets.
- **Nog niet**: de kaartlezer-GUI (vraag 1: ik weet niet welk scherm je bedoelt).


### 177. De powerbank steek je in je bril, met een draad die je sleept (gebouwd, 19 december, versie 2.45, protocol 64)

Jouw wens (showcase 152): de powerbank laadt niet altijd vanzelf op; je steekt hem in de bril, de bril werkt zolang hij laadt niet, en het insteken gaat via een GUI waarin je het draadje er echt naartoe sleept. Nu (hoofdstuk 150) vult een powerbank in je inventaris je bril elke seconde bij.

Mijn lezing: een scherm waar je de powerbank en de bril ziet, en een draad van de powerbank naar de aansluiting van de bril trekt (zoals de kabels in de Groups-app). Zolang hij verbonden is, laadt de bril en doet hij verder niets (geen HUD, geen stem). Een powerbank in je inventaris laadt niet meer vanzelf.

- [ ] Open: zie vragen 2 en 3.

GEBOUWD (19 december): een powerbank laadt alleen als de draad in je bril zit. Rechtsklik met de powerbank in je hand opent `PowerBankScreen`: sleep de draad van de powerbank naar de aansluiting van de bril; sleep de stekker bij de bril weg om hem eruit te halen. Zolang hij laadt is de bril uit (geen HUD, geen stem, geen verbruik, zonder laatste zin of uitvalbeeld) en hij gaat er zelf uit als de powerbank leeg is of de bril vol. Eén draad tegelijk. Mijn voorstellen voor vraag 2 en 3 zijn dus gebouwd. Berichten `PowerBankOpenPayload` en `PowerBankPlugPayload` (protocol 64), data component `powerbank_plugged`, test `power_bank_tops_up_glasses` bijgewerkt.

### 179. De vault door wordt een beveiligingsdeur met aparte deurblokken links en rechts, zoals een laserpoort (groot, gebouwd 19 december, versie 2.48)

Jouw wens (showcase 150): geen "vault door" meer maar een security door. Meer een blok zoals de laser doors, met een soepele sluiting, pixel per pixel, en de dikte van een laser-door-paneel. De deur heeft aan beide kanten een deurblok en de panelen schuiven van de zijkanten naar het midden. Een 3x3 heeft dus 6 deurblokken. Vervolg: 3 op elkaar links en 3 op elkaar rechts.

Nu (hoofdstuk 167, `vault`-pakket): een motorblok naast het gat plus panelen van obsidiaan-sterkte, alle maten 1x1 tot 4x4, hij opent op zijn naam, open kost stroom en zonder stroom sluit hij. Mijn bevinding: de motor staat nu aan één kant en de panelen zijn volle blokken; voor de nieuwe deur komen er twee motoren (links en rechts van het gat, op elke 3 hoogte één per kant), de panelen worden dunne schuifdelen (zoals de Laser Door) die per tick een paar pixels bewegen, en het sluiten stopt als iemand in de weg staat. Config: `[vault]` krijgt een schuifsnelheid; de naam Vault Door verhuist naar Security Door in taalbestanden, How it works en showcase.

Mijn lezing: per rij van de opening (of per 3 hoog) een motorblok links en rechts; de panelen zijn dun (de dikte van een Laser Door-paneel) en schuiven vloeiend naar het midden. Naam, stroom, "sluit zonder stroom" en de diagrammen blijven zoals ze zijn. De naam verandert overal van Vault Door naar Security Door.

- [ ] Open: zie vragen 9 en 10.

Antwoord (19 december): elke vorm van 1x1 tot 20x20, ook oneven of ongelijk (13x10, 5x3, ...). Gevolg voor het ontwerp: `MAX_SIZE` gaat van 4 naar 20 en de eigenschappen WIDTH en HEIGHT lopen tot 20; de sneak-cyclus langs 400 maten is dan onbruikbaar, dus de maat stel je in op een klein scherm met twee getallen (breed en hoog) in plaats van door te klikken. Een gat van 20x20 is 400 panelen: de bladen tekenen we per rij in één stuk (geen 400 aparte tekeningen), en een paneel dat de motor neerzet gaat per tick in groepen. Bovendien past de maat niet in een blokstand: hij komt in het blok-entity (de blokstand houdt alleen de richting en open of dicht).

Antwoord (19 december, tweede ronde): "bouw het zoals bij een rayshield emitter: per rij bouw je het, het kan van 1 tot 20 blokken ver gaan en moet aan beide kanten staan, de ene gaat max 10 blokken van de rand tot het midden en de ander van de andere kant tot het midden". Aparte blokken dus; oude vault doors blijven werken met hun nieuwe naam.

OPNIEUW GEBOUWD (19 december, versie 2.48): de deurmotor met maat (WIDTH/HEIGHT) is weg. Een deurblok (`VaultDoorBlock`, blok-id `vault_door`) kijkt, net als een laserzender, naar het gat; recht tegenover hem, tot 20 blokken verder, staat een deurblok dat terugkijkt. Ieder schuift een dun blad (2 pixels) van zijn kant tot de helft van het gat (hooguit 10 blokken); de panelen in het gat zijn dun (`AXIS`). Een rij is één paar; een kolom van drie deurblokken links en drie rechts is een deur van drie hoog (zes blokken in totaal). Deurblokken die elkaar raken, en elk paar tegenover elkaar, zijn samen één deur met één naam ("Security door 1", zoals een laserpoort: `Networks.members`, `DeviceNames`); open, dicht, stroom en de diagrammen werken voor de hele deur. Elk open deurblok betaalt zijn eigen stroom (`vaultDoorUpkeep`), dus een grotere deur kost meer; zonder stroom sluit de hele deur. Een gat is dicht als de panelen er staan; iemand in het gat = wachten. Sneak + lege hand zegt hoe breed het gat is of dat de overkant ontbreekt. Een deurblok weghalen haalt de panelen van zijn gat weg. Zonder overkant of verder dan 20 blokken: geen gat, geen panelen. Tests: negen (`VaultDoorGameTests`). Let op: de How it works-scène "The vault door" (`DefenceScenes.vaultDoor`, in de werkboom van een andere sessie) toont nog de oude motor met panelen en moet opnieuw gemaakt worden.

GEBOUWD (19 december, eerste ronde, zonder jouw antwoorden): de deur heet overal Security Door (de blok-id's blijven `vault_door` en `vault_door_panel`, zodat oude werelden blijven werken). Het paneel is nu een dunne plaat van 2 pixels (`AXIS`, de goede kant op; een oud paneel wordt bij het vullen vervangen). Bij open en dicht schuiven twee bladen (`VaultDoorRenderer`): één vanaf de linkerkant van de opening en één vanaf de rechterkant, elk tot het midden, in `[power] vaultDoorSlideTicks` (30 ticks). Open haalt de panelen meteen weg en de bladen schuiven terug; dicht laat de bladen eerst naar het midden schuiven en zet dan pas de panelen neer (iemand in de weg: wachten, zoals voorheen). Mijn lezing van de zes deurblokken: er is nog steeds één motor (die de naam, de stroom en de diagrammen heeft); de muur aan beide kanten is de behuizing. Aparte behuizingsblokken links en rechts komen er alleen als jij dat wilt (vraag 9). Tests: `vault_door_opens_and_closes_by_name` wacht nu op het schuiven.

### 180. Uit je showcase-notities van 19 december, 19:39 (gebouwd 19 december)

- [x] **Handboeien: geen lead meer** (showcase 119): "ik wil dat de handcuff lead er niet meer is, ik wil dat je gewoon geboeid wordt maar de persoon niet meer vast hebt". Dus: geen vasthouder, geen ketting naar de handen van de ander, geen handen-vooruit-pose voor wie vasthoudt. Je boeit iemand en klaar; de geboeide loopt vrij rond met zijn handen op de rug. Wat vervalt: `Handcuffs.toggleHold`, de `holder` in `Handcuffs.State`, het stuk ketting in `CuffRenderer`, de pose `CuffArmPoses.HOLDING`, en in de config `holdDistance` en `letGo`. Los komt hij met een Handcuff Key of door lang sluipen (zoals nu). GEBOUWD: `toggleHold`, de vasthouder-logica, `hold()`, het stuk ketting in `CuffRenderer` en de handen-vooruit-pose zijn weg (`State.holder` blijft in het opgeslagen formaat, maar is altijd leeg); rechtsklik met de boeien op een geboeide doet niets; een soldaat wurmt zich na `struggleSeconds` los (jouw antwoord: goed); `holdDistance` en `letGo` zijn geen instellingen meer. Tests bijgewerkt.
- [x] **Scanner-textures in de stijl van de andere lezers** (showcase 148): mijn 32x32 plaatjes (hoofdstuk 176) passen niet bij de keycardlezer en het codepaneel. Voorstel: terug naar 16x16 met precies dezelfde rand, hetzelfde scherm, gleuf en lampje als `keycard_reader_front`, en alleen het symbool anders (een vingerafdruk van ongeveer 10x9 pixels, de ogen twee keer 5x4). GEBOUWD (jouw antwoord: ja): 16x16 met precies de opbouw van de keycardlezer (rand, lampje, kop, scherm met het symbool in de kleur van de stand, gleuf), `tools/generate_scanner_textures_hd.py`.

## Nog nooit in het spel bekeken

De automatische tests draaien zonder beeld: ze controleren wat er gebeurt, niet hoe het
eruitziet. Dit is gebouwd maar door mij nooit gezien. Laat het weten als iets er raar uitziet.

- [ ] **Een f-tekst in een when-regel (hoofdstuk 135)**: met tests gecontroleerd, niet in het spel gezien. Probeer: (1) zet
      bovenaan `room = "Lab"` en daaronder `when keycard(f"{room} door"):` met `accept()`: werkt je lezer "Lab door"? (2)
      Help in een serverdiagram: staan `say(f"This is test {count}")` en `when keycard(f"{room}"):` er helemaal, en past
      hun uitleg op twee regels? (3) Wissel naar de blokjes: staat op het when-blokje `keycard($"{room} door")`, en geeft
      Save na `room = "Vault"` in het room-blokje een werkende "Vault door"?
- [ ] **Lag en de kick tijdens een raid (hoofdstuk 134)**: met tests gecontroleerd, niet met een echte server en een
      echt spel. Probeer op je server met de nieuwe jar: (1) staat in het logboek van je spel bij het joinen
      "[config] ... numbers from imttech.toml loaded" (en niet meer "Cannot call getFullPath()")? (2) Vlieg naar een plek
      waar nog geen wereld is: komen er nog "Received synced attachments from unknown chunk"-meldingen als er een
      Biebia-toren of -bunker ontstaat? En zie je de kabels in zo'n gebouw wel gewoon liggen? (3) Kabels trekken en
      weghalen in je basis: verschijnen en verdwijnen ze bij een vriend die ernaast staat? (4) Kabels achter je: kijk
      snel om (ook in F5), verdwijnt er nergens een kabel die je zou moeten zien? (5) Een Arc Lamp aan te weinig
      zonnepanelen: knippert hij nog maar zelden? En een lichtschakelaar werkt toch meteen? (6) Een raid met Threat Scan
      aan en veel drones, mobs en kogels om je heen: blijf je in het spel?
- [ ] **De kabelrol (hoofdstuk 132)**: in de tests gecontroleerd, niet in het spel gezien. (1) Houd met een kabelrol de
      knop vast, kijk even in de lucht en loop zo'n 30 blokken door, kijk dan naar de vloer: begint daar een nieuwe lijn
      (zonder kabel door de muur), en zie je "New cable line" boven je werkbalk? (2) Trek een hoek en kijk terug naar het
      begin: komt er geen tweede kabel bij? (3) Loop met de knop ingedrukt door een Nether-portaal: legt hij aan de andere
      kant niets meer?
- [ ] **De SD-kaart (hoofdstuk 130)**: met tests en de rondleiding gecontroleerd (sc01 tot sc10), maar niet met de muis
      gespeeld en niet met twee echte spelers. Probeer: (1) steek een kaart in je kern (rechtsklik) en haal hem eruit
      (sneak + lege hand): zie je het kaartje vooraan, en komt hij in je hand? (2) In Logic: klik op SD, zet een programma
      erop met Copy en een met Copy locked, en kijk of het lijstje klopt. (3) Geef de kaart aan een vriend: kan hij op zijn
      kern installeren, het programma op slot aanzetten of op zijn RC Car laden, maar nergens de code zien? (4) In Files:
      sleep een notitie op sd, en van de kaart terug op ..: wordt het gekopieerd? (5) Een kaart in een Computer van je
      receptie: zie je op die pc de kaart van de kast (niet die van de kern)?
- [ ] **Namen met een getal (hoofdstuk 131)**: met tests gecontroleerd, maar niet in het spel gezien. Probeer: (1) zet drie
      relais "gate 0", "gate 1" en "gate 2" neer en typ `for i in range(3):` met daaronder `on(f"gate {i}")`: kleurt
      `f"gate {i}"` zoals `$"..."` (de `{i}` in de kleur van code), en zegt Save groen "Saved ..." zonder "no device
      called"? (2) Help > NAMES: staat `on(f"gate {i}") in a loop` er helemaal, en past de uitleg eronder op twee regels?
      (3) Een programma met een def uit een global script en een commentaar: staat je commentaar er nog na het sluiten en
      opnieuw openen van de desktop?
- [ ] **De Speaker (hoofdstuk 126 en 136)**: met tests en de rondleiding gecontroleerd (sp01 tot sp08), maar nooit echt
      gehoord. Probeer: (1) Files op je kern, map sounds, +Sound: een echte mp4 van je gsm of een download (of sleep hem op
      het venster); staat hij erin met zijn lengte, en hoor je hem met een dubbelklik? (2) Een diagram met
      `playsound("naam", "all")` (zonder .mp4): klinkt hij goed, uit de goede richting, en hoort een vriend hem ook (na
      een seconde ophalen)? (3) `playtext("Alarm armed", "all")` met de stem van I.M.T geïnstalleerd: hoor je de zin uit
      de speaker, helemaal, en is de sirene zolang stil? En een vriend zonder stem: ziet hij "Speaker 1: Alarm armed" in
      de chat? (4) Een `while true:`-lus met `playsound` en `wait(...)`: stopt hij meteen als je het diagram uitzet?
      (5) Een speaker die vóór vandaag een eigen geluid had: staat dat nu in sounds van zijn kern?
- [ ] **Lege nieuwe programma's en templates (hoofdstuk 125)**: met tests gecontroleerd en gezien op screenshots
      (`-Ponly=templates`, tp01 tot tp08), maar niet met de muis gespeeld. Probeer: (1) + > Robot program: is het leeg, met
      grijze uitleg eronder? (2) Schrijf iets, klik links onder je diagrammen op Templates, typ een naam en Save as
      template. (3) Nog eens + > Robot program: staat je template in de grijze uitleg, en staat de code erin na één klik?
      Ctrl+Z: weer leeg? (4) Sluit Minecraft en open een andere wereld of de server: zijn je templates er nog?
- [ ] **Een lange PoE-kabel (hoofdstuk 124)**: alleen met tests gecontroleerd. Probeer: (1) je lange PoE-kabel van
      vandaag: staat de camera (of lezer) aan het eind nu op "online" in Devices, en heeft hij beeld? (2) Staat hij ver
      weg, open dan de desktop bij je basis: komt hij binnen een paar seconden op "online", ook als je er niet bij bent
      geweest? (3) Haal je kaart langs een lezer aan het eind: zie je het vakje vertrekken? (4) Merk je lag als je een heel
      lange kabel legt?
- [ ] **Tab zonder voorbeeldgetal (hoofdstuk 127)**: alleen met een test gecontroleerd. Probeer in de app Logic, in een
      blok: (1) typ `wa`, druk op Ctrl+Spatie en dan op Tab: staat er `wait()` met de cursor tussen de haakjes? (2) typ
      `pul`, Ctrl+Spatie, Tab, en kies een apparaat met Tab: staat de cursor daarna in `pulse("Lamp", |)`?

- [ ] **Je bril verbinden met een security core (hoofdstuk 122 en 123)**: met tests gecontroleerd en gezien op screenshots
      (`-Ponly=uplink`, ul09 tot ul20), maar niet met de muis gespeeld. Probeer: (1) G-menu, tabblad Systems, Datacenter: typ het IP (de app Status van je kern) en je wachtwoord.
      Staat er daarna onder Datacenter de naam van je kern in het groen, en is de rode regel in je HUD weg? Staat nachtzicht
      nu op Tech? (2) Een fout wachtwoord: staat de rode melding netjes boven de knoppen? (3) Laat een vriend verbinden met
      je wachtwoord: krijg je een bericht, en zie je hem in de app Monitor onder RUNNING ("Glasses: ...")? (4) Zet een nieuw
      wachtwoord: staat er bij jullie allebei DATACENTER PASSWORD CHANGED? (5) De tooltip van de bril: "Datacenter: ..."?
- [ ] **De arm tot vijf hoog (hoofdstuk 121)**: met tests en screenshots gecontroleerd, niet gespeeld. Probeer: (1) laat
      de auto een kamer of gang van 5 of 6 hoog uitminen met de `dig` uit LEESMIJ; (2) kijk van dichtbij omhoog naar de
      boor: blijft de auto zichtbaar? (3) ziet de mast er goed uit op vijf hoog, ook terwijl hij schuift?
- [ ] **Je zone blijft geladen (hoofdstuk 120)**: alleen met tests gecontroleerd. Probeer: (1) open de app Zone: zie je op de
      kaart groene vlakken onder je kubussen, met de rand van 10 blokken erbuiten, en linksonder "N chunks kept loaded"? Valt
      het vakje nergens over iets belangrijks heen? (2) Zet een
      torentje of een generator in je basis, loop meer dan 200 blokken weg (of log uit en weer in): draait alles nog (een
      generator die verder brandt, een RC Car die verder mijnt)? (3) Zet je kern ver van je zone (tot 500 blokken, met een
      netwerkkabel ertussen): werken de lezers en torentjes in je zone als je daar staat? (4) Merkt je server iets van de
      geladen zones (lag)?

- [ ] **RC programs op de server (hoofdstuk 119)**: met tests gecontroleerd en gezien op screenshots (`-Ponly=rccar`), maar
      niet met de muis gespeeld. Probeer: (1) schrijf in de app Logic een RC program (**+**, **RC program**), zet je auto
      in je basis en laad het met de knop Program op de auto; (2) verander het op de server: zegt de app Robots "older
      than on the server", en laadt Program daar de nieuwe versie? (3) rijd de auto buiten je basis en druk op Program:
      staat er waarom het niet kan? (4) met een vriend die vertrouwd is in je basis: kan hij een RC program op jouw auto
      laden, en een vreemde niet?
- [ ] **Kernen vlak bij elkaar en de zone als bereik (hoofdstuk 117)**: alleen met tests gecontroleerd, niet gespeeld en
      nooit met een tweede speler. Probeer: (1) zet twee kernen vlak naast elkaar zonder zone: lukt het? (2) Laat een vriend
      (of een tweede account) een kern in jouw zone zetten, ook terwijl je generator uit staat: zegt het spel "This is inside
      the protected zone of ..."? (3) Doe een Autoscan: ligt de rand nu 10 blokken van je kamers, en kun je een kubus tot
      500 blokken van je kern tekenen? (4) Laat een robot je zone uit lopen: verliest hij zijn verbinding, en voelt dat goed,
      of moet een kern met een zone toch ook buiten zijn zone reiken?
- [ ] **Het opslagsysteem (hoofdstuk 113)**: met tests gecontroleerd en gezien op screenshots (`-Ponly=storage`), maar niet
      met de muis gespeeld en nooit met een tweede speler. Probeer: (1) bouw een kleine kistenkamer zoals het voorbeeld
      in de LEESMIJ (de interface, de auto ervoor met zijn neus ernaartoe, rechts een gang langs stapels van drie
      kisten), typ het voorbeeld en de functie `scan` over, koppel de auto op het tabblad Cars, druk op scan en bestel
      dan iets. (2) Plak een Chest Sensor op een kist en verbind hem met een netwerkkabel of een router: verandert het
      getal in het scherm meteen als je iets in de kist legt? (3) Leg spullen in op het tabblad Store. (4) Schrijf een
      eigen programma, bijvoorbeeld een dat met `order.x` recht naar de goede kist rijdt. (5) Voelt het tempo goed (de arm
      0,3 seconde per blok, nemen 0,4 seconde, de laadplaat 50 FE per tick: `[rcCar]`)? (6) Met een vriend op je server:
      krijgt hij het scherm van jouw interface niet, en opent zijn auto geen kisten in jouw zone?
- [ ] **De Router (hoofdstuk 112)**: met tests gecontroleerd en gezien op screenshots (`-Ponly=router`), maar niet met de
      muis gespeeld en nooit met een tweede speler. Probeer: (1) zet een router neer bij je kern (verbindt hij vanzelf,
      en pakt hij je losse apparaten?), zet er een relais bij en schakel het met je bril; haal dan de stroom van de
      router weg (zegt I.M.T dat het relais geen netwerk heeft?). (2) Zet een tweede router verderop en kijk in zijn
      scherm of hij aan de eerste hangt. (3) Met een vriend op je server: krijgt hij het scherm van jouw router niet, en
      ziet hij in het scherm van zijn eigen router jouw apparaten niet? (4) Voelen 32 blokken en 10 plekken goed
      (`[network] routerRange`, `routerDevices`)?
- [ ] **I.M.T minder sterk (hoofdstuk 106)**: met tests gecontroleerd en de schermen gezien op screenshots
      (`-Ponly=uplink`), maar niet gespeeld, en de app Monitor met een bril die bezig is heb ik niet gezien. Probeer:
      (1) **zonder datacenter** in survival: staat er NO DATACENTER in je HUD en onder de acties in het
      G-menu, en werken nachtzicht en je schild nog? (2) **met een datacenter van één CPU**: de doelwit-analyse aan,
      navigeren en dan een satellietaanval (lukt), daarna meteen een ertsen-scan (zegt I.M.T "busy"?); kijk in de app
      Monitor naar BRAIN, RAM, SSD en RUNNING terwijl je iets doet. Voelen de getallen goed (`[uplink]`), of is één CPU te
      veel of te weinig? (3) **de Nether**: zet je escorte aan, ga door een portaal (komen ze mee, en zegt I.M.T hoeveel?),
      probeer een zwerm (NO DRONES HERE), zet de escorte uit (staan ze op "With you" in je arsenaal?), stuur dan een
      verkenner, en ga terug (hangt alles weer "In orbit"?). Ook in het End. (4) Voelt **1 minuut** wachten op de
      ertsen-scan goed (`scanner.oreScanWait`)?
- [ ] **De grote update (hoofdstuk 103)**: alles gezien op screenshots en met tests gecontroleerd, maar niet met de muis
      gespeeld en nooit met een vriend. Probeer: (1) luister naar de drie **gedempte schoten** (9mm, rifle en shotgun):
      die heb ik gemeten (dof en kort) maar niet kunnen beluisteren; (2) schiet met elk nieuw wapen en zeg het als de
      terugslag, de schade of het herladen niet goed voelt (de getallen staan onder `[guns]`); (3) ga een bunker in:
      zijn de soldaten met een MP5, een AK-47, een AWP of een Remington 870 te sterk of te zwak (`[raven]`)? (4) op het
      plaatje in je inventaris steekt een wapen met een lang magazijn, een kijker of een demper een pixel buiten zijn
      vakje: stoort dat, dan maak ik het plaatje kleiner.
- [ ] **De keycard aan je nek (hoofdstuk 100)**: gezien op screenshots (`-Ponly=neck`), niet met de muis gespeeld en nooit
      met Curios. Probeer: een kaart in je nekvakje (met Curios: het slot Necklace), dan met een zwaard in je hand het wiel
      en de keycard rechtsboven; houd hem tegen een lezer (komt je zwaard terug?), scroll naar een ander vakje, en laat
      een vriend hem van achteren stelen.
- [ ] **Geen naamtag in een zone (hoofdstuk 99)**: alleen met een test gecontroleerd, want het heeft twee spelers nodig.
      Probeer op je server met een vriend: ga in je zone staan (ziet hij je naam niet meer, ook niet door een muur?),
      vertrouw hem in de app Access (ziet hij hem dan wel?), en zet de stroom van je kern uit.
- [ ] **Het rugzakvakje van een lichaam (hoofdstuk 98)**: gezien op `pk40b_body_pack_slot`, niet met de muis gespeeld,
      en nooit met Curios. Probeer met Curios (jouw profiel): ga dood met een rugzak, holster en pouches om (ligt de
      rugzak op de rug van je lichaam?), klik op het rugzakvakje, en probeer Everything back (gaat alles terug in je
      Curios-slots?).
- [ ] **Markeren en later afsturen (hoofdstuk 97)**: alleen met een test gecontroleerd. Probeer: markeer een vriend
      (met PvP aan) of een dier, kijk naar de lucht en kies de precisieraket of een spionagedrone; laat hem wegrennen
      (staat "Marked: 1" nog in je HUD?), en kijk wat I.M.T zegt als hij buiten het bereik is.
- [ ] **De lege bril (hoofdstuk 96)**: het uitvalbeeld gezien op screenshots (`-Ponly=deadbattery`), maar haar laatste
      zin en het uitschakelgeluid nooit gehoord. Probeer: laat je bril leeglopen terwijl je hem draagt (klinkt het zacht
      genoeg, en zegt ze "Battery depleted"?), druk dan op G en je andere brilknoppen (gebeurt er echt niets?), en laad
      hem op met de bril op je hoofd als dat kan (start hij opnieuw op?).
- [ ] **Camerabeelden van ver, op je server (hoofdstuk 94)**: gezien in de rondleiding (ook met Sodium), nooit op een echte
      server met vrienden. Probeer: een camera aan een lange kabel (meer dan 200 blokken) en kijk met de laptop van ver;
      een schermmuur van 8 x 6 vol camera's (laggt het, of duurt het lang voor alles beeld heeft?); een vriend die voor een
      camera ver weg rondloopt (zie je hem bewegen?). Voelt 48 blokken kijken goed (`cameraFeedDistance` in
      `imttech-client.toml`)?
- [ ] **Een camera hernoemen met sneak + rechtsklik (hoofdstuk 93)**: gezien op screenshots (`c06b` tot `c06d`), niet met
      de muis gespeeld.
- [ ] **"On a job" in je arsenaal (hoofdstuk 88)**: alleen met tests gecontroleerd. Probeer: een lange rit met de
      autopiloot of al sprintend, daarna het arsenaal (G > Satellite & Arsenal > Arsenal):
      staat alles weer op "In orbit"? Ook: een vrachtdrone naar een kist ver weg, met de escorte aan door een portaal, en
      een spionagedrone op iemand die door een portaal gaat.

- [ ] **De Electric Furnace (hoofdstuk 87)**: niet met de muis gespeeld. Probeer: iets smelten tegen een generator en met
      een stroomkabel, shift-klik op het resultaat (krijg je de ervaring?), trechters erboven, opzij en eronder, en kijk of
      hij gloeit en licht geeft terwijl hij werkt en weer uitgaat als hij klaar is. Is twee keer zo snel als een oven
      goed, of wil je hem sneller of trager (`electricFurnaceSpeed`)?

- [ ] **Kabels maken en de drie soorten kabels (hoofdstuk 85)**: het scherm van de Polymerizer en de Crusher met koper
      zijn gezien op screenshots, maar niet met de muis gespeeld. Probeer: rechtsklik met een emmer water (tot de tank
      vol is), een emmer in het emmervakje, shift-klik met kool, trechters erboven en eronder, en buizen van Create die
      water in de tank pompen. Kijk ook of een PoE-kabel naast een stroomkabel of een Crusher er echt los van ligt (geen
      verbindingsstukje meer), en bekijk de nieuwe uitleg "Making cables" (W op de Polymerizer).

- [ ] **Diagrammen: 1 CPU per 10 apparaten (hoofdstuk 86)**: de rekenregel is getest en de app Monitor gezien op een
      screenshot, maar niet gespeeld. Probeer een basis met 1 CPU: tot 10 apparaten in je diagrammen gaat alles meteen;
      zet er 15 in (de app Monitor zegt "15 / 10 devices, 50% slower") en voel hoe lang een lezer dan op zijn groene lampje
      wacht (3 s). Voelt 10% per apparaat goed, of moet het anders (`logicSlowerPerDevice`, `logicDevicesPerCpu`)?

- [ ] **Landen met de drones (hoofdstuk 80)**: alleen met tests op de server gecontroleerd. Probeer op een server: hoog
      vliegen en sluipen (blijf je hangen tot vlak boven de grond, en sta je dan meteen?), "Land" in het G-menu, je bril
      afzetten tijdens het vliegen, en een EMP-granaat op je eigen drone. Voelt de daalsnelheid goed (`landSpeed` in
      de config, nu 0,35 blok per tick)?

- [ ] **Het tabblad "Make parts" van de Gunsmith Table (hoofdstuk 78)**: gezien op screenshots (`-Ponly=glock`: `gl18` tot
      `gl18e`), niet met de muis gespeeld. Probeer: de tabbladen bovenaan, een wapen links kiezen (ook scrollen op die
      lijst), een tegel kiezen, Make (komt het onderdeel in je inventaris, worden de getallen rechts meteen lager?), en of
      de kleine tekst en de tegels goed leesbaar zijn op jouw GUI-schaal.

- [ ] **How it works (hoofdstuk 63)**: gezien op screenshots (`-Ponly=howto`, ht01 tot ht19), niet met de muis gespeeld.
      Probeer: in je inventaris je muis op een Battery Casing en W vasthouden (op jouw AZERTY-toetsenbord: Z); voelt 0,6
      seconde goed? Slepen en scrollen in het wereldje, de knoppen onderaan, klikken op de tijdlijn, een blok aanwijzen,
      Esc (ben je terug in je inventaris?), en het knopje ? rechtsboven. Ook in een kist en in JEI. Hoor je de tikjes van
      de blokken (niet te hard? `howToVolume`), en is het platform mooi genoeg op jouw GUI-schaal? Sinds stap 6 ook: kloppen
      de acht nieuwe animaties met hoe jij het speelt (de kern, keycards, het codepaneel, laserpoorten, stroom, kabels,
      netwerk, het laadstation), en zijn de plaatjes van de desktop en de apps leesbaar?

- [ ] **De sluipaanval en het oog zonder bril (hoofdstuk 61)**: gezien op screenshots (`-Ponly=guards`, hg02, hg03,
      hg07 tot hg12), niet gespeeld. Probeer: sluip achter een bewaker met een zwaard (staat "Takedown" onder je vizier,
      ook net naast zijn rug?), klik (grijp je hem, worstelt hij twee seconden en sta je zolang stil? schudt je beeld niet
      te hard?), laat eens los door weg te vliegen of te teleporteren (draait hij zich om?), en kijk of het kleinere oog
      en het "?"/"!" op jouw GUI-schaal nog goed te zien zijn.

- [ ] **De onderdelen in je inventaris (hoofdstuk 59)**: gezien op screenshots (`-Ponly=creative`: `ct03_weapons`,
      `ct03_weapons_b_glock_parts`, `ct03_weapons_c_laser_parts`; en `lp10`), niet gespeeld. Kijk of je op jouw
      GUI-schaal de onderdelen uit elkaar houdt (frame, slede, loop, veer, slagpin, trekker; de zes laseronderdelen per
      geweer, titanium en netherite) en of een onderdeel op de grond en in je hand (F5) goed ligt.
- [ ] **Het nieuwe wiel (hoofdstuk 56)**: gezien op screenshots (`-Ponly=gear,sling`), maar niet met de muis gespeeld.
      Lopen met Alt vast is sinds stap 7 wel gemeten met echte toetsaanslagen (W, ook als je al liep). Probeer: Alt
      vasthouden, naar een tegel schuiven en loslaten (kiest hij meteen, zonder klik?); Alt kort tikken (gaat hij meteen
      weer dicht?); met Alt vast Shift, Ctrl en de spatiebalk (sluip, sprint en spring je door? en met "sluipen: toggle"
      aan?); na een klik op een tegel Alt vasthouden (blijft het wiel dicht tot je loslaat?); de twee pouch-knoppen
      ernaast; en of het midden leesbaar is op jouw GUI-schaal.
- [ ] **Lasergeweren laden en lossen (hoofdstuk 57)**: getest en op screenshots (`-Ponly=guns`, `g08b`-`g08d`), niet
      gespeeld. Probeer: R zonder pouch (komt de cel eruit, met de korte animatie?), rechtsklik met een cel in je hand
      (gaat hij in het geweer in je werkbalk, hoor je de klik?), U met een pouch om (komt hij in de pouch?).
- [ ] **De magazijnpouch met zes vakjes (hoofdstuk 58)**: op screenshots (ge05, ge08, sl05), niet gespeeld. Kijk of de
      pouch op je heup (twee rijen diep) niet raar uitsteekt en of het keuzescherm met twee rijen van drie leesbaar is.
- [ ] **De lasergeweren uit onderdelen en de slings (hoofdstuk 55)**: gezien op screenshots (`-Ponly=laserparts,sling`) en
      met tests, maar niet met de muis gespeeld. Probeer: de Laser Workbench (sleep een frame, de rest, de Nether Star en de
      sling; haal de kern er weer uit), een netherite onderdeel maken (een titanium onderdeel plus twee netherite ingots),
      schieten tot een onderdeel versleten is (zet `laserWearFactor` hoog om het snel te zien), een rifle met sling in het
      sling-vakje onder het craftraster, het wiel met je Glock in je hand (de Glock moet in de holster gaan), R met cellen in
      je pouch, en in F5 de geweren op je rug en voor je borst (hangen ze goed, zitten de banden mooi?). Met Curios erbij: het
      slot "Sling" (ongetest).

- [ ] **De generatorkamer van de toren, de bewakers en het diagram (hoofdstuk 54)**: gezien op screenshots (`-Ponly=powerroom`)
      als los stuk, en met tests, maar niet in een echte toren gespeeld. Probeer: een nieuwe wereld, `/locate structure
      imttech:biebia_tower`, versla de bewaker in de lobby, houd zijn staff-kaart tegen de lezer "Power door" (de poort
      moet acht seconden uitgaan en in het logboek van de kern komt "Staff card at the generator room"), hak het luik
      VENT 3B weg, en trek de stroomkast eruit (de hele toren moet donker worden). Hack de kern en kijk of "Generator
      room" in de app Logic staat en de zenders "Power gate" heten in Devices.
- [ ] **Raiddrones tegen een zone (hoofdstuk 54)**: alleen met tests. Probeer: een zone met torentjes, wacht op een raid
      (of `/imttech raid`), en kijk of de drones buiten je basis aankomen, sticky frags op je muur gooien en EMP's op je
      torentjes.
- [ ] **Raven-soldaten met de wapens van de mod (hoofdstuk 54)**: gezien op screenshots, de bunker niet opnieuw gespeeld.
      Probeer: de bunker, en kijk of de soldaten met Glocks en lasergeweren je raken, of de granaten over muren komen,
      en of de Laser Turrets van de bunker op je schieten tot je de kern bij de reactor hackt.
- [ ] **Torens en bunkers uit kamers (hoofdstuk 51)**: gezien op screenshots (`-Ponly=rooms`, en showcase 112) op vlak land,
      maar niet in een echte wereld. Probeer: `/locate structure imttech:biebia_tower` in een nieuwe wereld en kijk of de
      verdiepingen netjes op elkaar staan (de terrassen, de liftkoker), of de kern het hele gebouw beveiligt en of de
      lasers in de lasergang aan staan; `/locate structure imttech:biebia_bunker` en kijk of de zalen aansluiten en de
      laserwanden stroom hebben. Een oude wereld houdt zijn oude toren en bunker.
- [ ] **De I.M.T Phone (hoofdstuk 50)**: gezien op screenshots (`-Ponly=phone`, en showcase 111), maar niet zelf gespeeld.
      Probeer: een telefoon verbinden, een PIN kiezen, hem ver van je basis openen en een verzoek beantwoorden; een vriend
      laten proberen met een foute PIN (jij moet het horen); hem blokkeren in Access. Kijk of de kleine desktop met zes
      apps er goed uitziet, en of de app Messages leesbaar is.
- [ ] **Autorisatiecodes en de Auth Console (hoofdstuk 49)**: gezien op screenshots (`-Ponly=auth`, en showcase 110), maar
      niet zelf gespeeld. Probeer: de code in Status aflezen en op een paneel typen met `auth.valid` in je diagram; in
      Settings de lengte en de minuten veranderen (de code verspringt meteen bij een andere lengte); een vriend op de
      console laten drukken en antwoorden in Requests (ook via de laptop). Kijk of de knoppen [-] [+] in Settings op jouw
      scherm netjes naast elkaar staan.
- [ ] **Handboeien (hoofdstuk 48)**: gezien op screenshots (`-Ponly=cuffs`, en showcase 109), maar niet zelf gespeeld met
      een echte tweede speler. Probeer: iemand boeien (twee seconden vasthouden), kijk of het **touw** en het bandje om
      zijn polsen er goed uitzien, of hij lekker **meekomt** als je wegloopt (ook trappen op), of hij echt niets kan, en
      of het worstelen (30 seconden sluipen) klopt. Een robot: na de sleutel moet zijn programma weer lopen.
- [ ] **De Power Battery (hoofdstuk 47)**: gezien op screenshots (`-Ponly=battery`, en showcase 108), maar niet zelf gespeeld.
      Probeer: een doos van casing bouwen met cellen erin en een poort in de wand, een kabel van je generatoren naar de
      poort, en dan rechtsklik op de poort. Kijk of het scherm klopt met wat je net doet (laden, verbruiken, tekort),
      of de lijst DEVICES je apparaten noemt, en of een vreemde kabel (Mekanism, Create Crafts & Additions) de
      batterij vult of leegt.
- [ ] **Forge Energy (hoofdstuk 46)**: alleen getest. Probeer een oude wereld: na het laden moeten je bril, je
      generatoren en je robots evenveel stroom hebben als eerst (maar dan in FE, maal tien), en `imttech.toml`
      moet `energyUnits = 2` hebben met alle stroomgetallen maal tien. Zet eens een machine van een andere mod
      tegen een zonnepaneel: hij moet vollopen.
- [ ] **De schermmuur (hoofdstuk 31)**: gezien op screenshots (`-Ponly=camerawall`, en showcase 105), maar niet zelf gespeeld.
      Probeer: monitoren tegen een muur, een PoE-kabel naar je kern, en dan slepen in het instelscherm. Kijk of het **slepen** lekker
      werkt, of de beelden scherp genoeg zijn, of je spel niet trager wordt bij veel beelden tegelijk (`cameraFeedFps` en
      `cameraFeedBudgetMs` in `imttech-client.toml`), en of het **donkerblauwe icoontje** op een lege monitor mooi is.
- [ ] **Schieten met `write` en `aim` (hoofdstuk 31)**: een wapen dat aan staat, schiet zodra het klaar is. Klopt het zo voor jou dat
      een robot met een Scan wacht tot hij iemand ziet, in plaats van recht vooruit te schieten?
- [ ] **De laptop overal en de Computer met Monitor (hoofdstuk 40)**: gezien op screenshots (`-Ponly=computers`, en
      showcase 103 en 104), maar niet zelf gespeeld. Probeer: een wachtwoord op je kern zetten (Settings), het IP uit
      Status, en ver weg rechtsklikken met de Hacking Laptop; een Computer met een netwerkkabel en stroom, een Monitor
      ertegen, en in de app Computers een paar apps op View en Use; dan als vriend (of met een tweede account) op de
      monitor klikken. Kijk of het **model van de monitor** goed staat (het voetje, het toetsenbord, het licht van het
      scherm), of de app Computers op jouw schermgrootte past, en of "view only" duidelijk genoeg is.
- [ ] **Het netwerk (hoofdstuk 38)**: gezien op screenshots (`-Ponly=network`, en showcase 101 en 102), maar niet zelf
      gespeeld. Probeer: kern + generator + netwerkkabel naar een lezer (en zonder kabel: niets); een schaar door de
      netwerkkabel; één stroomkabel op de kern en een PoE-kabel naar een camera; een poort van de switch uit; een
      netwerkknop en -hendel in een diagram. Kijk of de **kleuren** goed zijn (grijs, wit, groen; door de muur heen met de
      bril), of het **vakje** en de **gele streepjes** niet te druk of te snel zijn (de snelheid staat in
      `client/CableTraffic`, hoe vaak in `[network] flowSeconds`), en of de modellen van de knop en de hendel er goed
      uitzien (aan de muur, op de vloer, aan het plafond). Een oude wereld: zet `[network] required = false` in
      `imttech.toml`, of leg de kabels.
- [ ] **De wapens (hoofdstuk 35)**: gezien op screenshots, maar niet zelf gespeeld. Probeer vooral hoe de **geweren
      voelen** (de terugslag, hoe snel het geweer schiet, hoe groot het geweer en je armen in beeld zijn, het richten en
      de kijker van de sniper) en of de **getallen** kloppen (schade, schoten per cel, herlaadtijd: alles in `[weapons]`).
      En de **geluiden**: ik kan niet luisteren. Klinken de vier schoten, de cel eruit en erin, de grendel, de EMP-klap,
      het sissen van de rook, de knal en de piep van de flashbang goed, en niet te hard? Van de flashbang: is het witte
      scherm niet te lang, en mag het andere geluid gedempt blijven?
Sinds de screenshot-rondleiding wél gezien en in orde: de HUD (met doelanalyse), het G-menu,
alle schermen, de holotafel in alle drie de standen, het harnas op je lijf en hoe de drones en
raiddrones eruitzien.

- [ ] Hoe het vliegen *aanvoelt* (de getallen kloppen, maar dat moet je zelf proberen)
- [ ] Raiddrones: hoe ze bewegen en aanvallen
- [ ] De **rayshield-geluiden** (7 oktober): ik kan niet luisteren. Klinken het zoemen, "vwoem" en
      de knetter goed, en is het zoemen niet te hard of te zacht?
      Jouw reactie: het zoemen "mag zachter en minder vaak", en daarna: "het mag altijd geluid maken
      maar gewoon heel stil/subtiel". Nu: het zoemt weer aan één stuk door, maar heel stil
      (laserwand 0,07 in plaats van 0,45, koepel 0,12 in plaats van 1,0); zenders tot 8 blokken uit
      elkaar zoemen samen (een poort zoemt niet dubbel); en het geluid zelf is rustiger (bijna geen
      knetter, een tragere "wom", de hoge tonen eraf). Zelf bijstellen: `rayshieldHumVolume` in
      `config/imttech-client.toml` (1 = zo, 2 = dubbel, 0 = uit).
- [ ] **De blokjes-editor met de muis**: slepen, draadjes trekken en zoomen heb ik alleen
      nagerekend en op screenshots gezien, niet zelf met een muis gedaan.
- [ ] **Het datacenter (8 oktober)**: de knoppen van de apps Backup en Monitor heb ik alleen via de
      server getest en op screenshots gezien, niet met de muis aangeklikt. En speel zelf of de
      getallen goed voelen: hoeveel fans je nodig hebt, hoe snel het warm wordt (ongeveer een
      minuut), hoe lang I.M.T erbij nadenkt (1 CPU +8 s), en of vuur van een brandend rack niet
      te makkelijk een houten basis afbrandt. Alles staat in de config onder `[logic]`.
- [ ] **Zones en de Remote Frag (8-9 en 26 oktober)**: gezien op screenshots, niet zelf gespeeld. Kijk zelf of de
      rand niet te fel of te zwak is (vooral dichtbij, tegen je eigen muur), of de muisklikken in de app Zone goed
      werken (typen in de vakjes, de kaart), of het doorknippen goed klinkt, en of de getallen goed voelen: hoeveel
      frags een muur kost (steen 1, obsidiaan 4, de kern 8), hoe groot het gat is, en hoeveel stroom een grote zone
      kost. Op obsidiaan zie je de barsten bijna niet (zo tekent Minecraft barsten). Alles staat in de config onder
      `[breach]`, `[weapons]` en `[security]`.
- [ ] **Barsten herstellen (9 oktober)**: gezien op screenshots en in de showcase, niet zelf gespeeld.
      Luister of de Crusher (een heel zachte slijpsteen) en de Compactor (een heel zachte zuiger) goed
      klinken, en of de getallen goed voelen: 15% zwakker per keer plamuren, 5 seconden per blok in een
      machine. Een gebarsten blok van obsidiaan ziet er in je hand bijna uit als gewoon obsidiaan (net
      als de barsten in de wereld). Alles staat in de config onder `[breach]` en `[repair]`.
- [ ] **Inbreken (9 oktober)**: gezien op screenshots en in de showcase, maar niet zelf met een muis
      gespeeld. Probeer of het draaien met links- en rechtsklik, het vegen met de muisknop ingedrukt en
      het slepen in de zak goed aanvoelen, en of de getallen kloppen: de tijden van het stroomcircuit
      (60 tot 40 seconden), 1 seconde voor ALARM, de lengte + 2 pogingen bij een paneel, en hoe snel de
      meter NOTICED vol loopt (te makkelijk of te moeilijk?). Alles staat in de config onder `[bypass]`,
      behalve de meter (die staat in `client/pickpocket/PocketScreen`).
- [ ] **De draden van een laserzender (25 oktober)**: gezien op screenshots en in de showcase, niet zelf met een muis
      gespeeld. Voelt de zaklamp goed (zijn de draden in het donker te goed of te slecht te zien?), is 40 tot 60
      seconden goed, en is 1 Computer Chip voor herstellen genoeg? Alles staat in de config onder `[bypass]`; hoe donker
      de draden zijn, staat in `client/bypass/WireScreen` (`WIRE_DARK`).

Opgevallen in de showcase (door mij, op screenshots; nog uitzoeken):

- [ ] Raiddrones die komen omdat je in een Biebia's Industries Tower sloopt. Dat kan de test niet nadoen:
      een testwereld weet niet dat een geplaatst gebouw een "Biebia's Industries Tower" is.
- [ ] **De Arc Lamp (9 oktober)**: gezien op screenshots en in de showcase, op een vlak veld. Kijk zelf
      in je eigen wereld (heuvels, grotten, een huis) of het licht er goed uitziet, of het opnieuw meten
      na bouwen snel genoeg gaat, en of je spel niet hapert als je de lamp aan- of uitzet. (De gloed: "mag
      volledig weg", 13 oktober, is weg.) Sinds 13 oktober ook: zet een lamp in een kamer en kijk of de
      kamers ernaast donker blijven, en of de bundel door een open deur er goed uitziet.
- [ ] **Het scherm van de laserzender (13 oktober)**: gezien op screenshots en in de showcase. Probeer zelf
      of sluipen + klikken met een lege hand fijn werkt, of je met een kabelrol nu makkelijk kabels legt,
      en of een liggende wand er goed uitziet (op de screenshots wel: `73_laser_flat`).
- [ ] **Inbraak- en uitbraakoefening (18 oktober)**: getest met 4 nieuwe tests en gezien op `tr08`-`tr09`. Probeer zelf in
      survival: zet het Start-blok op Break-in drill en breek in je eigen basis in. Schieten je torentjes, laserwanden en
      robots echt op je, zie je je zone-rand niet meer, en voelt de hack met de laptop goed? Een uitbraak: bouw een cel,
      zet het Goal-blok erbuiten en ontsnap (met vrije klimblokken of C4). Zeg het als je een gat vindt waardoor je je
      basis tijdens de oefening toch nog kunt bedienen.
- [ ] **Robots die niet meer bestaan (18 oktober)**: getest met 3 nieuwe tests en gezien op `rb26`. Probeer zelf in je
      wereld Bunker (met het nieuwe jar): ga naar je basis en open de app Robots. Na een paar seconden zijn Guard 1 tot
      en met 6 weg (het logboek van je kern zegt het per robot), en Guard 7, 8 en 9 blijven. Pak er een op met Pick up
      en zet hem terug: hij houdt zijn naam.
- [ ] **Training (16 oktober)**: gezien op screenshots (`tr01`-`tr07`) en in de showcase (87), getest met 9 nieuwe
      tests. Niet gehoord: de "zap" van een treffer, het aftellen en de "go!" (tikjes van een nootblok). Probeer zelf
      met een vriend als trainee (of jezelf, in survival): of 1 seconde trager en 1 seconde zonder nieuwe treffer goed
      voelen (`slowTicks`, `hitCooldown`), of je de blauwe flits rond je lijf nog genoeg ziet, of het knipperen van een
      lamp aan het End-blok duidelijk is (`endPulse`), en of de golven met `squad_down` lekker lopen. Ook: het
      instelscherm (Enter in het naamvak) en de mini-editor van End met de muis.
- [ ] **Security drones (16 oktober)**: gezien op screenshots (`sd01`-`sd11`, `t25`) en in de showcase (86 en 87),
      getest met 8 nieuwe tests. Niet gehoord: de rotors (sinds 19 oktober een eigen, heel zacht "brrr": is het stil
      genoeg, of juist te stil? `droneRotorVolume`; bij aan- en uitzetten nog de servo's van een robot) en het zachte
      laadzoemen op het dock. Probeer zelf: hoe het vliegen
      eruitziet (3 blokken per seconde, `droneSpeed`; blok voor blok met een klein stopje in elk midden), opstijgen
      en landen op het dock (ook als je hem uitzet terwijl hij ver weg is), `goto` rond een muur, een drone met
      lege batterij die valt, en of Biebia's drones in de hangar van een echte toren lastig genoeg (of te lastig)
      zijn. Ook: een drone op een dock van een vriend zetten (in zijn basis, als hij je vertrouwt).
- [ ] **Zien en schieten (16 oktober)**: gezien op screenshots (`rb20`-`rb25`) en in de showcase (85), getest met 7
      nieuwe tests. Probeer zelf: of de laser en het geweer goed voelen (schade, hoe snel, de geluiden "pew" en de
      knal: die heb ik niet gehoord), of een robot je echt niet door een muur ziet, de Ion Blaster op een robot die
      loopt (valt hij mooi neer? staat hij na een minuut weer op?), en het beeld van een robotcamera als hij loopt.
- [ ] **Robots programmeren (16 oktober)**: gezien op screenshots (`l16`-`l19`, `rb13`, `rb18`, `rb19`) en in de
      showcase (84), getest met 16 nieuwe tests. Probeer zelf: hoe het lopen eruitziet (blok voor blok, met een
      klein rukje als hij precies in het midden gaat staan: te snel of te traag? zie `walkFactor`), of
      `charge()` netjes zijn dock in en uit loopt vanaf verschillende plekken, en of een opdracht van de server
      (`order`) lekker voelt (hij stopt midden in zijn rondje). Ook: een robot die tegen een speler of dier
      aanloopt (na 2 seconden `robot.blocked`).
- [ ] **Solderen (16 oktober)**: gezien op screenshots (`rb14`-`rb17`) en in de showcase (83), getest met 4 nieuwe
      tests. Probeer zelf met de muis: een module slepen en vasthouden (voelt de hittebalk goed? is het groene vak
      te makkelijk of te moeilijk? zie `solderCold`/`solderHot`), of je een brug zonder Inspect echt over het
      hoofd ziet, rechtsklik om los te solderen, en de knal bij een kortsluiting (die heb ik niet gehoord).
- [ ] **Guard robots (16 oktober)**: gezien op screenshots (`rb01`-`rb13`) en in de showcase (82), getest met 15
      nieuwe tests. Niet gehoord: luister zelf naar de servo-stapjes, opstarten en uitschakelen, de klang als je
      hem slaat, en het laadzoemen op het dock (is het stil genoeg? `robotHumVolume`). Probeer zelf: slepen in de
      Robot Assembler (shift-klik zet een onderdeel in zijn eigen vakje), het draaiende voorbeeld, een robot op
      een dock zetten, aan (stapt hij mooi uit?) en uit (loopt hij terug en gaat hij er netjes in staan, ook
      als je hem eerst ver weg zet?), het robotscherm (Enter in het naamvak), en de app Robots.
- [ ] **De taal groeit (15 oktober)**: gezien op screenshots (`l12`-`l15`), getest met 8 nieuwe tests. Probeer
      zelf met de muis: het palet scrollen met het muiswiel, een SET-blokje met zijn vak Value, een lus-blokje
      met "do" en "after" verbinden, en of de fouten in begrijpelijk Engels staan als je iets verkeerd typt
      (`count has no value yet`, `break only works inside ...`).
- [ ] **Relaisgroepen (14 oktober)**: gezien op screenshots (`rl03`-`rl061`) en in de showcase. Probeer zelf
      of slepen in de app Groups op de desktop fijn werkt (ook met veel relais, als je moet scrollen). Sinds
      16 oktober stel je groepen alleen daar in.
- [ ] **Het naamscherm van de keycardlezer en het codepaneel (13 oktober)**: gezien op screenshots
      (`dr4`-`dr7`) en in de showcase. Probeer zelf of sluipen + rechtsklik met een lege hand fijn werkt, ook
      met een vriend in je Access en met een vreemde (die hoort bij een lezer "This keycard reader belongs to
      ...", en krijgt bij een paneel gewoon de toetsen).
- [ ] **Keycard-groepen (25 oktober)**: gezien op screenshots (`y05`-`y08`, `bp02`, `bp07`, `bp19`, `l01`). Probeer
      zelf of slepen in de app Keycards fijn werkt (een kaart op een groep, een groep op een groep, ook met veel
      kaarten of groepen, als je moet scrollen), en of de drie nieuwe kaartkleuren (rood, oranje, zwart) er in je
      hand goed uitzien.

---

## Open vragen

- [ ] **Samengevoegde cores: apparaten en diagrammen (149)**
      Nu: na het samenvoegen blijven de apparaten, keycards en diagrammen van de partner bij de partner werken; in de Devices van de host staan ze niet. Keycards van de partner werken wel bij de host.
      Waarom niet verhuisd: een diagram zoekt zijn apparaten op naam in het boek van zijn eigen kern. Verhuis ik de apparaten naar de host, dan breken de diagrammen van de partner, tenzij die mee verhuizen (en dan kunnen namen botsen).
      Vraag: wil je dat bij het samenvoegen ook de apparaten én de diagrammen van de partner naar de host gaan? Mijn voorstel: ja, met een nummer erachter als een naam al bestaat (bv. `gate 2`), en bij het ontkoppelen gaat alles weer terug.
- [ ] **Het harnas is rood en goud, de kleuren van Iron Man.** Andere kleuren? (nog niet gevraagd)
- [ ] **Hoofdstuk 106, de bril op je datacenter: weigeren of trager?** Past een verzoek niet meer op je datacenter, dan
      wordt het nu geweigerd ("Datacenter busy"). Bij je diagrammen en het brein koos jij "trager". Wil je dat hier ook
      (elk verzoek lukt, maar wacht langer op een zwak of druk datacenter)?
- [ ] **`player.name` na een knop, een hendel of een toegangsverzoek: ook weg?** (139)
      Jouw woorden: "je mag nergens checken op is owner of trusted bij keycard is dat al zo maar niet bij de rest"
      `player.trusted` en `player.owner` zijn overal weg, en een lezer en een codepaneel kennen ook geen naam meer. Na een netwerkknop, een hendel en een Auth Console kent een diagram de naam nog (`player.name`, voor "Senne is at the door"). Daarmee kan een diagram nog op een naam vergelijken (`if player.name == "..."`). Moet dat ook weg, zodat je alleen nog met de camera met face chip (hoofdstuk 146) weet wie het is?

- [ ] **"Relay '...' registered" bij het neerzetten van een relais: ook niet meer voorlezen?** (139)
      Jouw woorden: "het gaat over al de dingen die je aanpast op de core zoals 'relay saved in group' dat moet je niet zeggen, de bril dingen zijn wel goed"
      Stil zijn nu: een relais hernoemen, weghalen of omkeren, en alles met groepen. Zet je een relais neer, dan zegt I.M.T nog "Relay 'Relay 3' registered." Ik liet dat staan, omdat je dat niet op de core doet. Zeg het als dat ook stil moet.

- [ ] **Waar zitten de demper, de tweepoot en de verlengbuis op een lasergeweer?** (161)
      Jouw woorden: "al de attachments die in de game zitten mogen er wel opgezet worden"
      Mijn voorstel: de demper op de loop, de tweepoot onder de loop (één plek met de grip, je kiest er één), de verlengbuis achter de loop, op elk lasergeweer. Klopt dat, of zit het ergens anders?

**Uit jouw lijst van 27 november** (hoofdstuk 162 t/m 167):

- [ ] **Hoofdstuk 177: werkt de bril helemaal niet tijdens het laden?** Mijn voorstel: de bril is uit zolang de powerbank is ingestoken (geen HUD, geen stem), en de draad haal je er weer uit via hetzelfde scherm. Antwoord (19 december): goed.
- [ ] **Hoofdstuk 177: waar open je dat scherm?** Mijn voorstel: powerbank in je hand en rechtsklikken. Of via het G-wiel (dat staat zonder toets, zie "geen standaardtoetsen"). Antwoord (19 december): goed.
- [ ] **Hoofdstuk 179: telt de dikte mee in het gat?** Een 3x3 gat heeft 6 deurblokken (3 links, 3 rechts): sluit hij dan in het midden op een naad? En mag het gat ook 4x4, 2x3 enzovoort blijven (mijn voorstel: ja, links en rechts evenveel)? Antwoord (19 december): elke vorm van 1x1 tot 20x20, ook oneven of ongelijk (zie hoofdstuk 179). Nog open: komen er aparte deurblokken links en rechts van het gat, of is één motor met de muur als behuizing goed? Antwoord (19 december): aparte blokken links en rechts, zoals een laserpoort (zie hoofdstuk 179, opnieuw gebouwd).
- [ ] **Hoofdstuk 179: kunnen oude vault doors in je werelden blijven?** Mijn voorstel: ze krijgen de nieuwe naam en werken door als security door; de dikte verandert dan wel. Antwoord (19 december): goed.

- [ ] **Hoofdstuk 180: wat doen geboeide Raven-soldaten en robots zonder vasthouder?** Nu wurmt een soldaat zich los als niemand hem vasthoudt (30 seconden). Zonder vasthouder bestaat die regel niet meer. Mijn voorstel: ze wurmen zich na dezelfde tijd (instelbaar) nog steeds los, tenzij je ze met een Handcuff Key of door een nieuwe boei vastzet; een robot blijft geboeid tot hij een sleutel krijgt. Klopt dat? Antwoord (19 december): goed.
- [ ] **Hoofdstuk 180: wil je de scanners op 16x16, zoals de lezers, en hoeveel detail?** Mijn voorstel: 16x16 met dezelfde opbouw als de keycardlezer en een simpel maar herkenbaar symbool. Je wilde eerder juist veel detail (kleine pixels); zeg als je een tussenweg wilt (bijvoorbeeld 16x16 voor het blok en alleen in de GUI meer detail). Antwoord (19 december): ja.
## Ideeën die we nog niet gekozen hebben

Wel besproken, maar niet ingepland. Hier zodat ze niet verdwijnen.

**Gevecht**
- Laserkanon-handschoen als los item (nu zit de laser cannon in de borstplaat)
- ~~Mini-raketten die hun doel volgen~~ (gebouwd: `c030a4a`)
- "Veronica": onderdelen van een harnas die naar je toe vliegen
- ~~Drone-formaties (schild, pijl, cirkel)~~ (gebouwd: `065664e`)
- Het harnas: onder water ademen

**Basis en techniek**
- ~~Een werkbank die harnasdelen maakt~~ (gebouwd: de Suit Workbench, `61fde87`)
- Een I.M.T-AI-kern die passief onderzoek doet
- ~~Automatische torentjes die aan je relais-groepen hangen~~ (gebouwd: `53ff0b9`, ze staan in je redstone-lijst)
- ~~Energie-netwerk: kabels of een draadloos I.M.T-net~~ (gebouwd: de stroomkabels)
- ~~Holotafel: een stand die de ertsen in de buurt laat zien~~ (gebouwd: `6cd20ed`)

**Sfeer**
- Eigen geluiden. Alle 18 geluiden in `sounds.json` zijn nu vanilla-geluiden onder een andere
  naam (`beacon.activate`, `note_block.pling`). Echte I.M.T-tonen zouden veel schelen.
- Betere foutmeldingen bij Spotify en de stem-installatie

**Wereld**
- ~~Een tweede soort structuur met de onderdelen voor de volgende fase~~ (gebouwd: de Biebia's Industries-bunker, `163771b`)

---

## Besloten om niet te doen

- **Linux en Mac ondersteunen.** Alleen Windows; de stem en de AI draaien op Windows-programma's.
- **De mod publiceren.** Blijft voorlopig privé.
- **Naar een nieuwere Minecraft-versie.** Voorlopig 1.21.1.

