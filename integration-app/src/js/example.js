import { PoliBand } from '@polihealth/capacitor-band';
import { GalaxyWatch } from '@polihealth/capacitor-galaxy-watch';
import { SamsungHealth } from '@polihealth/capacitor-samsung-health';

// 세 플러그인을 한 앱에 함께 설치했을 때 빌드·등록되는지 확인하는 통합 테스트 앱
const log = (msg, obj) => {
  const el = document.getElementById('log');
  el.textContent = `${new Date().toLocaleTimeString()} ${msg} ${obj ? JSON.stringify(obj) : ''}\n` + el.textContent;
};
const run = (name, fn) => fn().then((r) => log(`${name} OK`, r)).catch((e) => log(`${name} 실패 [${e.code}] ${e.message}`));
window.init = () => run('밴드 권한', () => PoliBand.checkPermissions())
  .then(() => run('워치 권한', () => GalaxyWatch.checkPermissions()))
  .then(() => run('삼성헬스 권한', () => SamsungHealth.checkPermissions()));
window.perm = () => run('밴드 권한 요청', () => PoliBand.requestPermissions());
window.scan = () => run('밴드 검색', () => PoliBand.startScan());
window.disconnectAll = () => run('워치 상태', () => GalaxyWatch.isRunning());
