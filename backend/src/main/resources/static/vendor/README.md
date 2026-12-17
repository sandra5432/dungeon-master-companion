# Third-party frontend assets

These files are served directly by Spring Boot; the browser does not need a CDN or Google Fonts request.

- Marked 18.4.1 — npm package marked@18.4.1, lib/marked.umd.js (+ source map), MIT license.
- Cinzel variable 5.3.1 — npm package @fontsource-variable/cinzel@5.3.1, SIL Open Font License.
- Crimson Pro variable 5.3.1 — npm package @fontsource-variable/crimson-pro@5.3.1, SIL Open Font License.
- Inter variable 5.3.2 — npm package @fontsource-variable/inter@5.3.2, SIL Open Font License.

Fontsource CSS is retained with the original font family names used by app.css (the " Variable" suffix is removed). All referenced Unicode subsets and the requested Crimson Pro italic variant are included. When updating these assets, copy the corresponding license, CSS, referenced WOFF2 files and browser distribution, and bump the HTML asset versions.
