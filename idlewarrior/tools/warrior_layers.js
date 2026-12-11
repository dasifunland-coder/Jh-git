// 전사(또는 직업·동료) SVG를 부위별 투명 PNG로 나눈다:
//   node tools/warrior_layers.js <out dir> <size> <svg> <prefix> [<svg> <prefix> ...]
// <prefix>_body, _face_normal, _face_sad, _face_dead, _weapon 과 메뉴용 <prefix>_icon 이 나온다.
// 모든 PNG가 같은 좌표계를 쓰므로 게임에서는 그대로 겹쳐 그리고, 무기만 손잡이(64,66)를 축으로 돌린다.
const fs = require('fs'), path = require('path');
const { chromium } = require('playwright');
(async () => {
  const [out, size, ...rest] = process.argv.slice(2);
  const parts = { body: 'body', 'face-normal': 'face_normal', 'face-sad': 'face_sad', 'face-dead': 'face_dead', weapon: 'weapon' };
  const b = await chromium.launch();
  const p = await b.newPage({ viewport: { width: +size, height: +size } });
  const shot = async (svg, hide, file) => {
    await p.setContent(`<style>body{margin:0;background:transparent}svg{width:${size}px;height:${size}px}${hide}{display:none}</style>${svg}`);
    await p.screenshot({ path: path.join(out, file + '.png'), omitBackground: true });
  };
  for (let i = 0; i < rest.length; i += 2) {
    const svg = fs.readFileSync(rest[i], 'utf8'), pre = rest[i + 1];
    for (const [id, name] of Object.entries(parts)) {
      await shot(svg, Object.keys(parts).filter(k => k !== id).map(k => '#' + k).join(','), pre + '_' + name);
    }
    await shot(svg, '#face-sad,#face-dead', pre + '_icon');
  }
  await b.close();
})();
