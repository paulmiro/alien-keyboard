# Glyph data

The glyphs come from the [Xingyu](https://github.com/windlandneko/xingyu) fan font, which
extracts the game's word table (strokes, categories, definitions) and assigns frozen
codepoints. It is a git submodule in `third_party/xingyu`. On every build,
`generateGlyphAsset` checks that the data can still be read (file paths, CSV columns,
glyph format, codepoints and categories) and converts it into `lexicon.bin`.

To move to the newest Xingyu data:

```bash
./gradlew updateXingyu
```

This updates the submodule, verifies it, prints what changed and resets the submodule to
the previous commit if verification fails. Commit the bump afterwards:

```bash
git add third_party/xingyu
```
