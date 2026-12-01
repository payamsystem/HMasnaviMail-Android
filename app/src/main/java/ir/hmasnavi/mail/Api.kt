package ir.hmasnavi.mail

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

object Api {
    suspend fun login(username: String, password: String): String = withContext(Dispatchers.IO) {
        val payload = JSONObject().put("username", username).put("password", password).toString()
        val response = request("login", "POST", payload, null)
        response.optString("token").takeIf { it.isNotBlank() }
            ?: throw IllegalStateException(response.optString("error", "ورود ناموفق بود."))
    }

    suspend fun me(token: String): JSONObject = withContext(Dispatchers.IO) { request("me", "GET", null, token) }
    suspend fun overview(token: String): JSONObject = withContext(Dispatchers.IO) { request("overview", "GET", null, token) }
    suspend fun logout(token: String) = withContext(Dispatchers.IO) { request("logout", "POST", "{}", token) }

    private fun request(path: String, method: String, body: String?, token: String?): JSONObject {
        val conn = (URL(BuildConfig.API_BASE_URL.trimEnd('/') + "/" + path).openConnection() as HttpURLConnection)
        try {
            conn.requestMethod = method
            conn.connectTimeout = 15000
            conn.readTimeout = 20000
            conn.setRequestProperty("Accept", "application/json")
            if (body != null) {
                conn.doOutput = true
                conn.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            }
            if (token != null) conn.setRequestProperty("Authorization", "Bearer $token")
            val status = conn.responseCode
            val stream = if (status in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            val json = if (text.isBlank()) JSONObject() else JSONObject(text)
            if (status !in 200..299 || !json.optBoolean("ok", false)) {
                throw IllegalStateException(json.optString("error", "خطا در ارتباط با سرور ($status)"))
            }
            return json
        } finally {
            conn.disconnect()
        }
    }
}
