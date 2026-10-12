import { SamsungHealth } from '@polihealth/capacitor-samsung-health';

window.testEcho = () => {
    const inputValue = document.getElementById("echoInput").value;
    SamsungHealth.echo({ value: inputValue })
}
