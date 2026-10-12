import { PoliBand } from '@polihealth/capacitor-band';

window.testEcho = () => {
    const inputValue = document.getElementById("echoInput").value;
    PoliBand.echo({ value: inputValue })
}
