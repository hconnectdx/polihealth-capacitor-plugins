package kr.co.hconnect.polihealth.capacitor.galaxywatch

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.util.Log

/**
 * 앱 프로세스가 시작될 때(Application.onCreate 이전) 저장된 설정으로 워치 SDK를 초기화한다.
 *
 * 워치 수신 서비스는 앱 화면이 닫혀도 계속 돌고, 시스템이 프로세스를 다시 띄울 수도 있다.
 * 이때 웹뷰(플러그인)가 아직 없어도 SDK가 초기화되어 있어야 서비스가 정상 동작한다.
 * initialize() 를 한 번도 호출하지 않았다면 아무것도 하지 않는다.
 */
class WatchInitProvider : ContentProvider() {

    override fun onCreate(): Boolean {
        val ctx = context ?: return true
        try {
            WatchConfigStore.load(ctx)?.let { WatchSdk.init(ctx, it) }
        } catch (e: Exception) {
            Log.e("GalaxyWatchPlugin", "자동 초기화 실패: ${e.message}")
        }
        return true
    }

    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, selectionArgs: Array<out String>?, sortOrder: String?): Cursor? = null
    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int = 0
}
