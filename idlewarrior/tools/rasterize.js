// SVG를 투명 배경 PNG로 바꾼다: node tools/rasterize.js <in.svg> <out.png> [size=256]
// 안드로이드는 SVG를 바로 못 그리므로 빌드 전에 PNG로 만들어 res/drawable-nodpi 에 넣는다.
const fs = require('fs');
const { chromium } = require('playwright');
(async () => {
  const args = process.argv.slice(2);
  const size = +(args.length % 2 ? args.pop() : 256);
  const b = await chromium.launch();
  const p = await b.newPage({ viewport: { width: size, height: size } });
  for (let i = 0; i < args.length; i += 2) {
    const b64 = fs.readFileSync(args[i]).toString('base64');
    await p.setContent(`<body style="margin:0;background:transparent"><img style="width:${size}px;height:${size}px" src="data:image/svg+xml;base64,${b64}">`);
    await p.screenshot({ path: args[i + 1], omitBackground: true });
  }
  await b.close();
})();
