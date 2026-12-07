# TODO

## Calendar event from text

- [ ] **Multiple dates in one share** — When text lists more than one event datetime (e.g. [Calendar_Event_From_Text.md](Calendar_Event_From_Text.md) example 9: two performance lines), do not silently pick the first. Either let the user browse and choose an event, or apply a documented disambiguation rule. Parser currently returns `NoCalendarDate` with reason `Multiple event dates in text; cannot choose a single event`.

- [ ] **Smarter event titles** — Go beyond prefix-before-`, on <weekday>` and remainder stripping (see `TitleResolver`). Use HTML headings, sentence boundaries, boilerplate lists, and field labels; avoid location/date fragments and marketing noise; keep honoring `CalendarTitle.MAX_LENGTH` (or make limit user-configurable).