import { SamsungHealth } from '@polihealth/capacitor-samsung-health';

const log = (msg, obj) => {
  const el = document.getElementById('log');
  el.textContent = `${new Date().toLocaleTimeString()} ${msg} ${obj ? JSON.stringify(obj) : ''}\n` + el.textContent;
};
const run = (name, fn) => fn().then((r) => log(`${name} OK`, r)).catch((e) => log(`${name} 실패 [${e.code}] ${e.message}`));

window.check = () => run('권한 확인', () => SamsungHealth.checkPermissions());
window.req = () => run('권한 요청', () => SamsungHealth.requestPermissions());
window.read = (fn) => run(fn, () => SamsungHealth[fn]({ days: 7 }));
