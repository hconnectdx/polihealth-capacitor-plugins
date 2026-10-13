import { PoliBand } from '@polihealth/capacitor-band';

const log = (msg, obj) => {
  const el = document.getElementById('log');
  el.textContent = `${new Date().toLocaleTimeString()} ${msg} ${obj ? JSON.stringify(obj) : ''}\n` + el.textContent;
};
const run = (name, fn) => fn().then((r) => log(`${name} OK`, r)).catch((e) => log(`${name} 실패 [${e.code}] ${e.message}`));
const value = (id) => document.getElementById(id).value.trim();

PoliBand.addListener('deviceFound', (d) => {
  log('발견', d);
  const b = document.createElement('button');
  b.textContent = `${d.name ?? '(이름 없음)'}  ${d.deviceId}  ${d.rssi}dBm`;
  b.onclick = () => { window.lastDeviceId = d.deviceId; run('연결', () => PoliBand.connect({ deviceId: d.deviceId })); };
  document.getElementById('devices').appendChild(b);
});
PoliBand.addListener('connectionStateChange', (e) => log('연결 상태', e));
PoliBand.addListener('protocol', (e) => log(`프로토콜 ${e.type}`, e.data ?? {}));

window.init = () => run('초기화', () => PoliBand.initialize({ baseUrl: value('baseUrl') || 'https://example.invalid/', clientId: value('clientId') || '-', clientSecret: value('clientSecret') || '-' }));
window.perm = () => run('권한', () => PoliBand.requestPermissions());
window.scan = () => { document.getElementById('devices').innerHTML = ''; run('검색', () => PoliBand.startScan({ namePrefix: 'HB-' })); };
window.disconnectAll = () => run('연결 해제', () => PoliBand.disconnectAll());
window.restart = () => run('일상 재시작', () => PoliBand.restartDailyMeasurement({ deviceId: window.lastDeviceId }));
window.stopSleep = () => run('수면 종료', () => PoliBand.stopSleep({ deviceId: window.lastDeviceId }));
