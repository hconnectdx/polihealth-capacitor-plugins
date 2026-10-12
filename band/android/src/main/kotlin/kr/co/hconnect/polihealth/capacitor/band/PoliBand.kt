package kr.co.hconnect.polihealth.capacitor.band

import com.getcapacitor.Logger

class PoliBand {

    fun echo(value: String): String {
        Logger.info("Echo", value)

        return value
    }
}
