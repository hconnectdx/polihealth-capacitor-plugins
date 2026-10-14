import { PoliBand } from '@polihealth/capacitor-band';

const log = (msg, obj) => {
  console.log(`[PoliBandTest] ${msg} ${obj ? JSON.stringify(obj) : ''}`); // adb logcat 으로 확인
  const el = document.getElementById('log');
  el.textContent = `${new Date().toLocaleTimeString()} ${msg} ${obj ? JSON.stringify(obj) : ''}\n` + el.textContent;
};
const run = (name, fn) => fn().then((r) => log(`${name} OK`, r)).catch((e) => log(`${name} 실패 [${e.code}] ${e.message}`));
const value = (id) => document.getElementById(id).value.trim();

// .env.local 에 테스트 서버 정보가 있으면 미리 채운다 (커밋하지 않는 파일)
const env = import.meta.env;
[['baseUrl', env.VITE_BASE_URL], ['clientId', env.VITE_CLIENT_ID], ['clientSecret', env.VITE_CLIENT_SECRET], ['userSno', env.VITE_USER_SNO], ['userAge', env.VITE_USER_AGE]]
  .forEach(([id, v]) => { if (v) document.getElementById(id).value = v; });

PoliBand.addListener('deviceFound', (d) => {
  log('발견', d);
  const b = document.createElement('button');
  b.textContent = `${d.name ?? '(이름 없음)'}  ${d.deviceId}  ${d.rssi}dBm`;
  b.onclick = () => { window.lastDeviceId = d.deviceId; run('연결', () => PoliBand.connect({ deviceId: d.deviceId })); };
  document.getElementById('devices').appendChild(b);
});
PoliBand.addListener('connectionStateChange', (e) => log('연결 상태', e));
PoliBand.addListener('protocol', (e) => {
  if (e.type === 'PROTOCOL_6') return console.log('[PoliBandTest] P6'); // 수면 중 초당 1건이라 화면에는 생략
  log(`프로토콜 ${e.type}${e.isError ? ' ❌' : ''}`, { retCd: e.retCd, retMsg: e.retMsg, data: e.data });
});

window.init = () => run('초기화', () => PoliBand.initialize({ baseUrl: value('baseUrl') || 'https://example.invalid/', clientId: value('clientId') || '-', clientSecret: value('clientSecret') || '-' }))
  .then(() => value('userSno') && run('사용자', () => PoliBand.setUser({ userSno: Number(value('userSno')), userAge: Number(value('userAge') || 30) })));
window.perm = () => run('권한', () => PoliBand.requestPermissions());
window.scan = () => { document.getElementById('devices').innerHTML = ''; run('검색', () => PoliBand.startScan({ namePrefix: 'HB-' })); };
window.disconnectAll = () => run('연결 해제', () => PoliBand.disconnectAll());
window.restart = () => run('일상 재시작', () => PoliBand.restartDailyMeasurement({ deviceId: window.lastDeviceId }));
window.stopSleep = () => run('수면 종료', () => PoliBand.stopSleep({ deviceId: window.lastDeviceId }));

// 밴드 화면 변화를 손으로 기록해 끊김 시각(logcat·HCI 로그)과 맞춰 본다
window.mark = (what) => log(`표시: ${what}`);
