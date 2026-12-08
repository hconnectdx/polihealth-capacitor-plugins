import { PoliBand } from '@polihealth/capacitor-band';

const MAX_LOG_LINES = 500; // 오래 켜 두면 로그가 계속 쌓이므로 오래된 줄부터 지운다

// kind: 'start' | 'end' | 'error' — 측정 시작·종료를 로그에서 눈에 띄게 표시
const log = (msg, obj, kind) => {
  const text = `${new Date().toLocaleTimeString()} ${msg} ${obj ? JSON.stringify(obj) : ''}`;
  console.log(`[PoliBandTest] ${msg} ${obj ? JSON.stringify(obj) : ''}`); // adb logcat 으로 확인
  const el = document.getElementById('log');
  const line = document.createElement('div');
  line.textContent = text;
  if (kind) line.className = kind;
  el.prepend(line);
  while (el.childElementCount > MAX_LOG_LINES) el.lastElementChild.remove();
};
const run = (name, fn) => fn().then((r) => log(`${name} OK`, r)).catch((e) => log(`${name} 실패 [${e.code}] ${e.message}`, null, 'error'));
const value = (id) => document.getElementById(id).value.trim();

// 정보 입력 영역 접기/펼치기 (앱을 열 때마다 펼친 상태로 시작)
document.getElementById('infoToggle').addEventListener('click', (e) => {
  const open = e.currentTarget.getAttribute('aria-expanded') !== 'true';
  e.currentTarget.setAttribute('aria-expanded', String(open));
  document.getElementById('info').classList.toggle('closed', !open);
});
window.clearLog = () => { document.getElementById('log').innerHTML = ''; };

// .env.local 에 테스트 값이 있으면 미리 채운다 (커밋하지 않는 파일)
const env = import.meta.env;
[['server', env.VITE_SERVER], ['clientId', env.VITE_CLIENT_ID], ['clientSecret', env.VITE_CLIENT_SECRET],
  ['userSno', env.VITE_USER_SNO], ['userAge', env.VITE_USER_AGE], ['userWeight', env.VITE_USER_WEIGHT]]
  .forEach(([id, v]) => { if (v) document.getElementById(id).value = v; });

/**
 * 프로토콜 이벤트를 사람이 읽는 이름으로 바꾼다.
 * 일상: PROTOCOL_2_START 가 시작, PROTOCOL_2(혈압 결과)가 오면 끝. 별도 종료 이벤트는 없다.
 * 수면: PROTOCOL_4_SLEEP_START 가 시작, PROTOCOL_5_SLEEP_END(수면점수)가 종료.
 */
const PROTOCOL_LABELS = {
  PROTOCOL_2_START: ['▶ 일상 측정 시작', 'start'],
  PROTOCOL_2: ['■ 일상 측정 끝 · 혈압·스트레스·혈당변이도', 'end'],
  PROTOCOL_1: ['일상 결과 · 피부온도·조도·활동량'],
  PROTOCOL_3_HR_SpO2: ['일상 결과 · 심박·산소포화도'],
  PROTOCOL_4_SLEEP_START: ['▶ 수면 측정 시작', 'start'],
  PROTOCOL_5_SLEEP_END: ['■ 수면 측정 종료 · 수면점수', 'end'],
  PROTOCOL_7: ['수면 중 데이터 전송'],
  PROTOCOL_8: ['수면 중 데이터 전송'],
  PROTOCOL_9_HR_SpO2: ['수면 중 심박·산소포화도'],
};
const ERROR_LABELS = [
  ['PROTOCOL_2', '■ 일상 측정 실패'],
  ['PROTOCOL_1', '일상 결과 실패 · 피부온도·조도·활동량'],
  ['PROTOCOL_3', '일상 결과 실패 · 심박·산소포화도'],
  ['PROTOCOL_4', '▶ 수면 시작 실패'],
  ['PROTOCOL_5', '■ 수면 종료 실패'],
];
const describe = (e) => {
  if (e.isError) {
    const label = ERROR_LABELS.find(([prefix]) => e.type.startsWith(prefix))?.[1] ?? '오류';
    return [`❌ ${label}`, 'error'];
  }
  return PROTOCOL_LABELS[e.type] ?? ['프로토콜'];
};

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
  const [label, kind] = describe(e);
  log(`${label} [${e.type}]`, { retCd: e.retCd, retMsg: e.retMsg, data: e.data }, kind);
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
    userWeight: Number(value('userWeight') || 70), // 몸무게(kg, 정수) — 필수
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
