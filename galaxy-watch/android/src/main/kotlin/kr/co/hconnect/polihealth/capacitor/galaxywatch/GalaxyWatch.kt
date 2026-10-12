package kr.co.hconnect.polihealth.capacitor.galaxywatch

import com.getcapacitor.Logger

class GalaxyWatch {

    fun echo(value: String): String {
        Logger.info("Echo", value)

        return value
    }
}
