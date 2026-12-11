// 전사 SVG를 부위별 투명 PNG로 나눈다: node tools/warrior_layers.js <warrior.svg> <out dir> [size=256]
// 모든 PNG가 같은 좌표계를 쓰므로 게임에서는 그대로 겹쳐 그리고, 무기만 손잡이(64,66)를 축으로 돌린다.
const fs = require('fs'), path = require('path');
const { chromium } = require('playwright');
(async () => {
  const [src, out, size = '256'] = process.argv.slice(2);
  const svg = fs.readFileSync(src, 'utf8');
  const parts = { body: 'w_body', 'face-normal': 'w_face_normal', 'face-sad': 'w_face_sad', 'face-dead': 'w_face_dead', weapon: 'w_weapon' };
  const b = await chromium.launch();
  const p = await b.newPage({ viewport: { width: +size, height: +size } });
  for (const [id, name] of Object.entries(parts)) {
    const hide = Object.keys(parts).filter(k => k !== id).map(k => '#' + k).join(',');
    await p.setContent(`<style>body{margin:0;background:transparent}svg{width:${size}px;height:${size}px}${hide}{display:none}</style>${svg}`);
    await p.screenshot({ path: path.join(out, name + '.png'), omitBackground: true });
  }
  await b.close();
})();
