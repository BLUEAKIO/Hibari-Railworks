# Hoshino PSD sign fonts

The Hoshino platform-door sign uses fixed TrueType instances so Java 17 renders
the intended weights consistently. These files are bundled under the SIL Open
Font License in `OFL.txt`:

| File | Source | Figma role |
| --- | --- | --- |
| `noto_sans_sc_black.ttf` | [Noto Sans SC](https://github.com/google/fonts/tree/main/ofl/notosanssc), `wght=900` | Destination Chinese |
| `noto_sans_sc_medium.ttf` | [Noto Sans SC](https://github.com/google/fonts/tree/main/ofl/notosanssc), `wght=500` | Current and adjacent Chinese station names |
| `noto_sans_sc_regular.ttf` | [Noto Sans SC](https://github.com/google/fonts/tree/main/ofl/notosanssc), `wght=400` | English names and destination |
| `noto_sans_bold.ttf` | [Noto Sans](https://github.com/google/fonts/tree/main/ofl/notosans), `wght=700, wdth=100` | Upper platform-code badge |

The fixed instances were generated from the original variable fonts with
`fontTools.varLib.instancer` and are not copied from a player's installed fonts.

The Tokyo PSD cover uses `noto_serif_sc_tokyo.ttf` (Google Fonts Noto Serif SC,
variable weight) as a temporary Songti-style substitute for the Figma design's
MO UDShinGo SC Gb4. Latin text and codes continue to use the existing Noto Sans
SC. The serif font is licensed under the SIL Open Font License in
`NOTO_SERIF_SC_OFL.txt`; the proprietary Figma font is not bundled.
