import { GalaxyWatch } from '@polihealth/capacitor-galaxy-watch';

window.testEcho = () => {
    const inputValue = document.getElementById("echoInput").value;
    GalaxyWatch.echo({ value: inputValue })
}
