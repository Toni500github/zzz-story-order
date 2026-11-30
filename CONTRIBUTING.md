# Contributing story content

All story text lives in `content/`. You never need to touch Kotlin.

```
content/
  season-1/
    index.toml        season title, cover image, chapter order
    cover.svg
    ch1/
      index.toml      the chapter: summary and events
      img/            images used by this chapter
```

## Add a chapter

1. Copy an existing chapter folder, e.g. `content/season-1/ch1/`, to `content/season-1/ch5/`.
2. Edit its `index.toml` (title, summary, events).
3. Add `"ch5"` to `order = [...]` in `content/season-1/index.toml`.
4. Open a pull request. CI validates your files and tells you exactly what is wrong.

## Rules

- Folder names: lowercase letters, digits and `-` only (they become the URL).
- `summary`: blank line between paragraphs.
- Every image needs `alt` text describing it. Max 300 KB per image, webp preferred.
- `patch` is optional and must be a quoted string like `"1.0"`.
- In a chapter file, put `title`, `label`, `patch` and `summary` above the first `[[events]]`.

## Preview locally

```
./gradlew -t jsBrowserDevelopmentRun
```

then open http://localhost:8080. The `-t` flag rebuilds when you save a content file.
