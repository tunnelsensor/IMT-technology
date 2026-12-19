# I.M.T Technology — plan (index)

Het plan staat sinds 19 december in twee bestanden:

- **[plan_open.md](plan_open.md)** — alles wat nog open staat: afspraken, stand van zaken, hoofdstukken
  met `- [ ]`, "Nog nooit in het spel bekeken", "Open vragen", ideeën en wat we besloten niet te doen.
- **[plan_done.md](plan_done.md)** — alles wat afgevinkt (`- [x]`) is, per hoofdstuk.

Laatst gebruikte hoofdstuknummer: **180** (volgende: 181). Bij een nieuw hoofdstuk dit getal ophogen.

## Regels voor elke sessie (verplicht)

1. **Nieuw werk, ideeën, bugs en vragen** komen als `- [ ]` in **plan_open.md**, in het juiste
   hoofdstuk (of een nieuw hoofdstuk met het volgende nummer). Nooit in plan_done.md.
2. **Klaar met iets?** Verplaats het item (hele blok, met commit-hash/versie) van plan_open.md naar
   **plan_done.md**, onder een kop met hetzelfde hoofdstuknummer en dezelfde titel, en vink het af (`- [x]`).
   Was het hele hoofdstuk klaar, verplaats dan de hele kop met inhoud en haal hem uit plan_open.md.
3. **Niets dubbel**: een item staat in precies één van de twee bestanden. Zet je een item terug op
   open (bijv. een bug gevonden), verplaats het dan terug naar plan_open.md.
4. Een "Open vraag" die beantwoord is: antwoord erbij zetten, afvinken en naar plan_done.md
   (kop "Open vragen: beantwoord"). "Nog nooit bekeken" die je gezien hebt: idem ("nu gezien").
5. De stand van zaken (aantal tests, versie) bijwerken in plan_open.md.
6. Beide bestanden zijn CRLF; multi-line invoegingen via een python-splice.
