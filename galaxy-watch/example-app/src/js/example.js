import { GalaxyWatch } from '@polihealth/capacitor-galaxy-watch';

const MAX_LOG_LINES = 500; // 오래 켜 두면 로그가 계속 쌓이므로 오래된 줄부터 지운다

// kind: 'start' | 'end' | 'error' — 측정 시작·종료를 로그에서 눈에 띄게 표시
const log = (msg, obj, kind) => {
  const el = document.getElementById('log');
  const line = document.createElement('div');
  line.textContent = `${new Date().toLocaleTimeString()} ${msg} ${obj ? JSON.stringify(obj) : ''}`;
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
  ['userSno', env.VITE_USER_SNO], ['userAge', env.VITE_USER_AGE]]
  .forEach(([id, v]) => { if (v) document.getElementById(id).value = v; });

/**
 * 워치 이벤트를 사람이 읽는 이름으로 바꾼다.
 * 시작: measurementStarted(type ECG=일상, SLEEP=수면)  끝: dailyResult(일상), sleepFinished(수면)
 */
const MEASUREMENT_LABELS = { ECG: '▶ 일상 측정 시작', SLEEP: '▶ 수면 측정 시작', STOP: '■ 측정 중지' };
const describe = (ev, e) => {
  switch (ev) {
    case 'connected': return ['워치 연결됨'];
    case 'disconnected': return ['워치 연결 끊김'];
    case 'trackingStarted': return ['워치 측정 세션 시작'];
    case 'trackingFinished': return ['워치 측정 세션 종료'];
    case 'measurementStarted':
      return [MEASUREMENT_LABELS[e.type] ?? '측정 시작', e.type === 'STOP' ? 'end' : 'start'];
    case 'dailyResult':
      return e.success ? ['■ 일상 측정 끝 · 혈압·스트레스·혈당변이도', 'end'] : ['❌ 일상 측정 결과 실패', 'error'];
    case 'sleepChunkResult': return e.success ? ['수면 중간 결과 전송'] : ['❌ 수면 중간 결과 전송 실패', 'error'];
    case 'sleepFinished':
      return e.serverResponded ? ['■ 수면 측정 종료 · 수면점수', 'end'] : ['❌ 수면 종료 실패', 'error'];
    case 'error': return ['❌ 오류', 'error'];
    default: return [ev];
  }
};

for (const ev of ['connected', 'disconnected', 'trackingStarted', 'trackingFinished', 'measurementStarted',
  'dailyResult', 'sleepChunkResult', 'sleepFinished', 'error']) {
  GalaxyWatch.addListener(ev, (e) => {
    const [label, kind] = describe(ev, e);
    log(`${label} [${ev}]`, e, kind);
  });
}

// 1) 서버 선택 + 메일로 받은 인증 값  2) 로그인 정보
window.init = () => run('초기화', () => GalaxyWatch.initialize({
  server: value('server'),
  clientId: value('clientId'),
  clientSecret: value('clientSecret'),
}))
  .then(() => value('userSno') && run('사용자', () => GalaxyWatch.setUser({
    userSno: Number(value('userSno')),
    userAge: Number(value('userAge') || 30),
  })));
window.perm = () => run('권한', () => GalaxyWatch.requestPermissions());
window.start = () => run('시작', () => GalaxyWatch.start());
window.stop = () => run('종료', () => GalaxyWatch.stop());
window.stopSleep = () => run('수면 종료', () => GalaxyWatch.stopSleepMeasurement());
