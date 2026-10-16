import { GalaxyWatch } from '@polihealth/capacitor-galaxy-watch';

const log = (msg, obj) => {
  const el = document.getElementById('log');
  el.textContent = `${new Date().toLocaleTimeString()} ${msg} ${obj ? JSON.stringify(obj) : ''}\n` + el.textContent;
};
const run = (name, fn) => fn().then((r) => log(`${name} OK`, r)).catch((e) => log(`${name} 실패 [${e.code}] ${e.message}`));
const value = (id) => document.getElementById(id).value.trim();

for (const ev of ['connected', 'disconnected', 'trackingStarted', 'trackingFinished', 'measurementStarted',
  'dailyResult', 'sleepChunkResult', 'sleepFinished', 'error']) {
  GalaxyWatch.addListener(ev, (e) => log(ev, e));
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
