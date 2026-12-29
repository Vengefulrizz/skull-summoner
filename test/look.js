// Draws the app's real shaders and model in Chromium. Usage: node look.js REPO OUT.png
const fs = require('fs'), {chromium} = require('playwright'), [repo, out] = process.argv.slice(2);
const sh = n => fs.readFileSync(`${repo}/assets/shaders/${n}`, 'utf8');
const data = {s: ['skull.vert','skull.frag','ember.vert','ember.frag'].map(sh),
  bin: fs.readFileSync(`${repo}/assets/skull.bin`).toString('base64'), poses: JSON.parse(fs.readFileSync(`${repo}/build/poses.json`))};
(async () => {
  const b = await chromium.launch(), p = await b.newPage({viewport: {width: 1440, height: 880}});
  p.on('console', m => console.log(m.text())); p.on('pageerror', e => console.log(e));
  await p.setContent('<body style="margin:0;background:linear-gradient(90deg,#26282e 50%,#eee 50%)"><canvas width=1440 height=880>');
  await p.evaluate(({s, bin, poses}) => {
    const g = document.querySelector('canvas').getContext('webgl2', {antialias: true, alpha: true, premultipliedAlpha: true, preserveDrawingBuffer: true});
    const prog = (v, f) => { const q = g.createProgram(); [[g.VERTEX_SHADER, v], [g.FRAGMENT_SHADER, f]].forEach(([t, c]) => { const x = g.createShader(t); g.shaderSource(x, c); g.compileShader(x); if (!g.getShaderParameter(x, g.COMPILE_STATUS)) console.log(g.getShaderInfoLog(x)); g.attachShader(q, x); }); g.linkProgram(q); if (!g.getProgramParameter(q, g.LINK_STATUS)) console.log(g.getProgramInfoLog(q)); return q; };
    const A = prog(s[0], s[1]), B = prog(s[2], s[3]), raw = Uint8Array.from(atob(bin), c => c.charCodeAt(0));
    const [nv, nh, nj] = new Int32Array(raw.buffer, 0, 3), vao = g.createVertexArray(), none = g.createVertexArray();
    g.bindVertexArray(vao); g.bindBuffer(g.ARRAY_BUFFER, g.createBuffer()); g.bufferData(g.ARRAY_BUFFER, raw.subarray(12, 12 + nv * 24), g.STATIC_DRAW);
    g.bindBuffer(g.ELEMENT_ARRAY_BUFFER, g.createBuffer()); g.bufferData(g.ELEMENT_ARRAY_BUFFER, raw.subarray(12 + nv * 24), g.STATIC_DRAW);
    [[g.SHORT, 0], [g.BYTE, 8], [g.BYTE, 12], [g.BYTE, 16], [g.BYTE, 20]].forEach(([t, o], i) => { g.enableVertexAttribArray(i); g.vertexAttribPointer(i, 4, t, true, 24, o); });
    poses.forEach((q, i) => {
      g.viewport(i % 4 * 360, i < 4 ? 440 : 0, 360, 439); g.depthMask(true); g.enable(g.DEPTH_TEST); g.disable(g.BLEND);
      const u = (P, n) => g.getUniformLocation(P, n), m = (P, n, v) => g.uniformMatrix4fv(u(P, n), false, v);
      g.useProgram(A); m(A, 'uProj', q.proj); g.uniform1f(u(A, 'uShown'), q.shown); g.uniform1f(u(A, 'uEmber'), q.shown); g.bindVertexArray(vao);
      m(A, 'uView', q.head); g.uniform1f(u(A, 'uIsHead'), 1); g.drawElements(g.TRIANGLES, nh, g.UNSIGNED_INT, 0);
      m(A, 'uView', q.jaw); g.uniform1f(u(A, 'uIsHead'), 0); g.drawElements(g.TRIANGLES, nj, g.UNSIGNED_INT, nh * 4);
      g.depthMask(false); g.enable(g.BLEND); g.blendFunc(g.ONE, g.ONE_MINUS_SRC_ALPHA); g.useProgram(B); m(B, 'uProj', q.proj); m(B, 'uView', q.head); g.uniform1f(u(B, 'uGlow'), q.shown);
      g.bindVertexArray(none); g.drawArraysInstanced(g.TRIANGLE_STRIP, 0, 4, 2);
      const px = new Uint8Array(360 * 439 * 4); g.readPixels(i % 4 * 360, i < 4 ? 440 : 0, 360, 439, g.RGBA, g.UNSIGNED_BYTE, px);
      let cut = 0; for (let x = 0; x < 360; x++) cut += px[x * 4 + 3] > 0 || px[(438 * 360 + x) * 4 + 3] > 0; for (let y = 0; y < 439; y++) cut += px[y * 1440 + 3] > 0 || px[(y * 360 + 359) * 4 + 3] > 0;
      console.log('pose', i, cut ? 'CROPPED ' + cut : 'fits');
    });
    console.log('gl error', g.getError());
  }, data);
  await p.screenshot({path: out}); await b.close();
})();
