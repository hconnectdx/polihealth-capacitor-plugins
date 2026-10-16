import { PoliBand } from '@polihealth/capacitor-band';

const log = (msg, obj) => {
  console.log(`[PoliBandTest] ${msg} ${obj ? JSON.stringify(obj) : ''}`); // adb logcat 으로 확인
  const el = document.getElementById('log');
  el.textContent = `${new Date().toLocaleTimeString()} ${msg} ${obj ? JSON.stringify(obj) : ''}\n` + el.textContent;
};
const run = (name, fn) => fn().then((r) => log(`${name} OK`, r)).catch((e) => log(`${name} 실패 [${e.code}] ${e.message}`));
const value = (id) => document.getElementById(id).value.trim();

// .env.local 에 테스트 값이 있으면 미리 채운다 (커밋하지 않는 파일)
const env = import.meta.env;
[['server', env.VITE_SERVER], ['clientId', env.VITE_CLIENT_ID], ['clientSecret', env.VITE_CLIENT_SECRET],
  ['userSno', env.VITE_USER_SNO], ['userAge', env.VITE_USER_AGE]]
  .forEach(([id, v]) => { if (v) document.getElementById(id).value = v; });

PoliBand.addListener('deviceFound', (d) => {
  log('발견', d);
  const b = document.createElement('button');
  b.textContent = `${d.name ?? '(이름 없음)'}  ${d.deviceId}  ${d.rssi}dBm`;
  b.onclick = () => connectTo(d.deviceId);
  document.getElementById('devices').appendChild(b);
});
PoliBand.addListener('connectionStateChange', (e) => log('연결 상태', e));
PoliBand.addListener('protocol', (e) => {
  if (e.type === 'PROTOCOL_6') return; // 수면 중 초당 1건이라 화면에는 생략
  log(`프로토콜 ${e.type}${e.isError ? ' ❌' : ''}`, { retCd: e.retCd, retMsg: e.retMsg, data: e.data });
});

// 1) 서버 선택 + 메일로 받은 인증 값  2) 로그인 정보
window.init = () => run('초기화', () => PoliBand.initialize({
  server: value('server'),
  clientId: value('clientId'),
  clientSecret: value('clientSecret'),
}))
  .then(() => value('userSno') && run('사용자', () => PoliBand.setUser({
    userSno: Number(value('userSno')),
    userAge: Number(value('userAge') || 30),
  })));
// 연결한 밴드를 기억해 두었다가, 다음 실행 때 검색 없이 바로 연결한다.
// (이미 연결돼 있는 밴드는 검색에 나오지 않으므로, 앱을 다시 열었을 때는 이 방법으로 연결)
const LAST_KEY = 'polihealth.lastBandId';
const connectTo = (deviceId) => {
  window.lastDeviceId = deviceId;
  try { localStorage.setItem(LAST_KEY, deviceId); } catch (e) { /* 저장 실패는 무시 */ }
  return run('연결', () => PoliBand.connect({ deviceId }));
};
window.connectLast = () => {
  let id = null;
  try { id = localStorage.getItem(LAST_KEY); } catch (e) { /* 무시 */ }
  if (!id) return log('마지막 밴드 없음 — 먼저 검색해서 연결하세요');
  return connectTo(id);
};
window.perm = () => run('권한', () => PoliBand.requestPermissions());
window.scan = () => { document.getElementById('devices').innerHTML = ''; run('검색', () => PoliBand.startScan({ namePrefix: 'HB-' })); };
window.disconnectAll = () => run('연결 해제', () => PoliBand.disconnectAll());
window.stopSleep = () => run('수면 종료', () => PoliBand.stopSleep({ deviceId: window.lastDeviceId }));
