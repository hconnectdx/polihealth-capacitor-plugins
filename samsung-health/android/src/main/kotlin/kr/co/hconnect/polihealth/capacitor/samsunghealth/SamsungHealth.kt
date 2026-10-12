package kr.co.hconnect.polihealth.capacitor.samsunghealth

import com.getcapacitor.Logger

class SamsungHealth {

    fun echo(value: String): String {
        Logger.info("Echo", value)

        return value
    }
}
