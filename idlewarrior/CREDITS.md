# 출처

- 효과음(`res/raw/s_*.ogg`): "80 CC0 RPG SFX" (rubberduck, OpenGameArt.org). CC0 — 저작권 제한 없음.
  https://opengameart.org/content/80-cc0-rpg-sfx
  원본을 1.3초 이내, 모노 22kHz로 다듬어 넣었다.
- 그림(`gen/`, `res/drawable-nodpi/`): Claude API로 생성한 SVG를 PNG로 변환.

## 글꼴

- **Jua** (주아체) — The BM JUA Project Authors (배달의민족), SIL Open Font License 1.1. 게임의 모든 글자에 쓴다(Paper World 공통 글꼴).
  게임에 나오는 글자만 남긴 판을 `assets/idlewarrior/font/jua.ttf`에 넣었다 (`tools/subset_jua.py`). 라이선스 전문: `licenses/Jua-OFL.md`

- 손맛 효과음(`res/raw/s_enh_*.ogg`, `s_ward`, `s_drop_*`, `s_boss_win`): `tools/make_sfx.py`로 코드에서 직접 합성. 외부 소리 파일 없음.
