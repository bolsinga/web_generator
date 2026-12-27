# RFC 003: Generating the site

Status: Describes existing behavior · Updated: 2026-12-26 · Code: `src/com/bolsinga/site/Main.java`,
`src/com/bolsinga/web`, `src/com/bolsinga/music`, `src/com/bolsinga/diary`, `src/com/bolsinga/rss`,
`src/com/bolsinga/ical`

## Summary

`Main.generateSite` takes a `Music` and a `Diary` ([RFC 001](001-data-model.md)), however they
were read ([RFC 002](002-inputs.md)), and writes a complete static site: HTML 4.01 pages built with
ECS, CSS, an RSS feed, an iCalendar file and the JSON exports. The site is then copied to
bolsinga.com with rsync, which is outside this repo.

## Stages

```
Music + Diary
   │
   ├─ check: every venue has a show (stop)
   ├─ CSS.install                         styles/
   ├─ checks: similar artist names, markup warnings, name warnings (printed);
   │          missing artist IDs (stop)
   │
   ├─ singletons, made on first use: Settings, Lookup, Compare, Links
   │
   ├─ document creators queue one task per page group on the Backgrounder pool
   │    Diary: MainDocumentCreator, EntryRecordDocumentCreator, AltDocumentCreator
   │    Music: Artist-, Venue-, Show-, City-, TracksRecordDocumentCreator
   │
   ├─ on the main thread, while the pool works:
   │    ICal.generate        alt/<icalName>.ics
   │    RSS.generate         alt/<rssFile>
   │    JSON export          json/<musicJsonFile>.json, <showsJsonFile>.json, <diaryJsonFile>.json
   │
   └─ Main.complete: the pool shuts down, Main waits for every task, and the run fails
                     if any task failed
```

## Derived data

`Lookup` is built once from `Music`:

- HTML-escaped artist and venue names (`toHTMLSafe`) and album titles (`toHTMLText`).
- Shows per artist, per venue, and per city. The city key is the `cityformat` resource
  (`{0}, {1}`, city and state), so it needs every show's venue to have a location.
- Shows per state.
- For each artist or venue in a relation, the set of related ones, sorted.
- Counts used by stats and the home page.

`Compare` holds the orderings:

| Comparator | Order |
|---|---|
| `LIBRARY_COMPARATOR` | `simplify(sortname ?: name)`, ignoring case ([RFC 001](001-data-model.md)) |
| `ARTIST_COMPARATOR`, `VENUE_COMPARATOR` | library order |
| `DATE_COMPARATOR` | `year*10000 + month*100 + day`, unknown first |
| `SHOW_COMPARATOR` | date, then venue, then headliner |
| `*_STATS_COMPARATOR` | count descending, then library order |

## Site layout (`Links`)

| Path | Content |
|---|---|
| `index.html` | home: recent shows and diary entries, counts, last played song |
| `archives/<yyyy>.html` | diary entries by year |
| `archives/<eN>.html` | redirect to an entry |
| `archives/overview.html` | diary stats |
| `bands/<L>.html` | artists filed under letter `L` |
| `bands/<arN>.html` | redirect to an artist |
| `bands/stats.html` | shows per artist |
| `venues/<L>.html`, `venues/<vN>.html`, `venues/stats.html` | the same for venues |
| `dates/<yyyy>.html` | shows in a year, with month anchors (`#January`, `#Unknown`) |
| `dates/other.html` | shows with an unknown year |
| `dates/<shN>.html`, `dates/stats.html` | redirect to a show; shows per year |
| `cities/stats.html` | shows per city |
| `tracks/<L>.html`, `tracks/stats.html`, `tracks/albumstats.html` | albums and songs, from iTunes |
| `alt/index.html` | colophon and links |
| `alt/<icalName>.ics`, `alt/<rssFile>` | calendar and feed |
| `styles/<cssFile>` | CSS |
| `json/*.json` | exports ([RFC 002](002-inputs.md)) |

- **Letter pages.** The letter is the first character of `Compare.simplify(sortname ?: name)`,
  uppercased, so digits get pages too (`bands/1.html`). A non-word character files under `other`.
- **Redirect pages.** Every artist, venue, show and diary entry has its own
  `<dir>/<id>.html` with `og:` metadata and a `meta refresh` to `<page>#<id>`. Every internal link
  points at the redirect page, so the page an item is filed on can change without breaking links.
- **Anchors** inside a page are the item's ID.
- `@@ROOT_URL@@` in text becomes a relative path to the site root (`Encode`).
- Names, titles (diary entry titles included), addresses, show comments and diary entries are
  HTML, written into pages as they are, except that `Util.toHTMLSafe` escapes each `&` that doesn't
  start `&amp;`, `&gt;` or `&lt;`. So text may use tags and those three entities, and any other
  entity, such as `&#x267c;`, shows as written.
- Album and song titles from iTunes are plain text. `Util.toHTMLText` escapes them as
  `toHTMLSafe` does, and also every `<` and `>`, on the tracks pages, the artist pages' album lists
  and the home page's last played song.
- `og:title` and `og:description` go through `toHTMLSafe` too, in `RecordDocumentCreator`.
  A show's or entry's `og:description` is the first two sentences of its comment
  (`Util.getSentences`), with tags removed; an artist's or venue's is the `moreinfo` resource.
- Every page and redirect page has `og:url`: the `root` setting and the page's own path, so a
  redirect page's is itself, not the page it redirects to. A folder's `index.html` is the folder:
  `https://www.bolsinga.com/` and `…/alt/`.
- Every page and redirect page has `og:type`, an [Open Graph](https://ogp.me/#types) type. The
  redirect pages of diary entries and shows, which may have a comment, are `article`; every other
  page is `website`, the type for a page that is nothing more specific (`RedirectFactory.getType`).
- With the `appleAppID` setting, every page and redirect page has an `apple-itunes-app` tag, for
  Safari's Smart App Banner for the `bolsinga/site` app and the card for its App Clip. The App Clip
  opens `bands/`, `venues/` and `dates/` pages; the others get the banner. `appleAppID` is the app's
  App Store ID, the number in `apps.apple.com/app/id<number>`; without it there is no tag.
  `appClipBundleID` is the App Clip's bundle ID, `gdb.SiteApp.Clip`; without it the tag names only
  the app, for the banner.
- A venue's Apple Maps link (`Util.getMapsURL`) uses its `mapKitID`. Without one, it searches for
  the street, city and state, URL-encoded as one query value, so an `&` in the street is `%26`.

Every page has the same header: icon, CSS, RSS link, `og:` tags, the `apple-itunes-app` tag if there
is one, a navigator of nine sections, and a DuckDuckGo search form (`Util.getSearchForm`). The
site's domain is the last two parts of the host in the `root` setting (`https://www.bolsinga.com`
gives `bolsinga.com`), or the whole `root` if it has no such host. The search form is limited to
that domain, and the page title is built from it and the `sitepagetitle` resource.

## What each page uses

This is the field list `json-site` and `shows-site` must supply for the site to be unchanged.

| Page | Uses |
|---|---|
| show (`dates/`) | show `id`, `date`, `venue`, `artists` in order, `comment` (its first sentences become `og:description`) |
| venue (`venues/`) | venue `id`, `name`, `sortname`, `location.{street, city, state, web}`, `mapKitID` (Apple Maps link), related venues, the venue's shows |
| artist (`bands/`) | artist `id`, `name`, `sortname`, related artists, the artist's shows, and **albums** |
| cities | venue `location.city` and `location.state` for every show |
| tracks | albums and songs only |
| home | the `diaryCount` most recent shows and entries, counts of shows, artists, venues, songs and albums, and the **last played song** |
| RSS | the `recentCount` most recent shows and entries |
| iCal | every show with a full date, as an all-day event on that date that repeats yearly, so the calendar shows each show's anniversaries; shows with any unknown date part are left out. The summary is the artists, venue and year. Following RFC 5545, `,`, `;`, `\` and line breaks in TEXT values are escaped, and lines longer than 75 octets are folded without splitting a character (`VCalendar`) |
| diary | `Diary` title, statics, header, friends, colophon; entry `id`, `timestamp`, `title`, `comment` |

The most recent items (`Util.getRecentItems`) are shows and entries together, newest first. With
fewer shows and entries than the count, as in a small test archive, all of them are used.

Pages that change without iTunes data: artist pages (no album list, and a different redirect
title), all of `tracks/`, and the home page's counts and last played song.

Artist pages list shows in `Music.getShows()` order. Both readers sort shows with
`SHOW_COMPARATOR`, and the pages depend on that. Venue pages sort for themselves.

## Settings

`settings.properties` is not in this repo; it lives with the data. Its keys are read by
`SettingsProperties`: `contact`, `ico`, `webClipIcon`, `largeImage`,
`logoImage.{location,width,height,alt}`, `cssFile`, `rssFile`, `diaryCount`, `recentCount`, `root`,
`rssDescription`, `icalName`, `linksTitle`, `friendsTitle`, `showTime`, `copyrightStartYear`,
`diaryEntryTime`, `diaryJsonFile`, `musicJsonFile`, `showsJsonFile`, and the optional
`appleAppID` and `appClipBundleID`.

The site's own words (titles, formats, labels) are in `src/properties/config.properties`, which the
build copies to `web.properties` with the build ID filled in.

## Threading

`Backgrounder` is a fixed pool with one thread per processor, or `-Dweb.poolthreadcount=N`. Each
task writes one page group, and its redirect pages as a side effect.

- Anything a task throws, `Error`s included, is printed and counted, and the other tasks go on.
  When they have all finished, `Main.complete` fails the run if any failed. A page that can't be
  written throws from `RecordDocumentCreator`, so it counts as a failure.
- Anything thrown on the main thread, `Error`s included, ends the run with `System.exit(1)`, which
  also stops the pool's threads.
- **A run that exits 0 wrote every page.** Exit 1 means something failed; don't copy that site up.
- `Settings`, `Lookup`, `Compare` and `Links` are static, so a JVM can build one site.
- The data is read before the pool starts and isn't changed after, so tasks share it without
  locks. `json.Music` finishes each artist's album list right after reading the albums.

## System properties

| Property | Effect |
|---|---|
| `web.debug_output=true` | leaves out the date, generator and copyright year details, so output can be compared ([RFC 004](004-verifying-output.md)) |
| `web.poolthreadcount=N` | size of the thread pool |
