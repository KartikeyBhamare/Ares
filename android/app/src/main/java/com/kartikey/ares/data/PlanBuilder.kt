package com.kartikey.ares.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** A plan built from the person's text, for them to check before it replaces their own. */
data class PlanDraft(val plan: WeeklyPlan, val notes: List<String>)

/** Thrown with a message that can be shown to the user as is. */
class PlanBuilderException(message: String, cause: Throwable? = null) : Exception(message, cause)

/** Turns a written weekly plan ("Mon: push-ups 3x12, ...") into a [WeeklyPlan]. */
fun interface PlanBuilder {
    suspend fun build(text: String): PlanDraft

    companion object {
        /** The longest text the server accepts. */
        const val MAX_TEXT_LENGTH = 8000
    }
}

/**
 * Asks the Ares server (`api/plan.ts`, on Vercel), which asks Claude. The server holds the
 * Claude key and only answers people signed in to the app, so each request carries the
 * Firebase ID token from [idToken].
 */
class ServerPlanBuilder(
    private val idToken: suspend () -> String?,
    private val endpoint: String = ENDPOINT,
) : PlanBuilder {

    override suspend fun build(text: String): PlanDraft {
        val token = idToken() ?: throw PlanBuilderException("Sign in with Google to build a plan with Claude.")
        return withContext(Dispatchers.IO) {
            val connection = URL(endpoint).openConnection() as HttpURLConnection
            try {
                connection.requestMethod = "POST"
                connection.connectTimeout = 15_000
                // The server allows Claude up to two minutes.
                connection.readTimeout = 130_000
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                connection.setRequestProperty("Authorization", "Bearer $token")
                connection.outputStream.use { it.write(JSONObject().put("text", text).toString().toByteArray()) }
                val status = connection.responseCode
                val body = (if (status in 200..299) connection.inputStream else connection.errorStream)
                    ?.bufferedReader()?.use { it.readText() }
                    .orEmpty()
                readResponse(status, body)
            } catch (e: IOException) {
                throw PlanBuilderException("Couldn't reach the plan builder. Check your connection and try again.", e)
            } finally {
                connection.disconnect()
            }
        }
    }

    companion object {
        const val ENDPOINT = "https://ares-workout-log.vercel.app/api/plan"

        /** Reads the server's answer: `{plan, notes}`, or `{error}` with a message for the person. */
        fun readResponse(status: Int, body: String): PlanDraft {
            val json = try {
                JSONObject(body)
            } catch (e: JSONException) {
                null
            }
            if (status !in 200..299 || json == null) {
                val message = json?.optString("error")?.takeIf { it.isNotBlank() }
                    ?: if (status == 404) "The plan builder isn't on the server yet." else "The plan builder didn't answer properly (error $status). Try again."
                throw PlanBuilderException(message)
            }
            val plan = json.optJSONObject("plan")?.let { PlanJson.parse(it.toString()) } ?: WeeklyPlan()
            val notes = json.optJSONArray("notes")?.let { array ->
                (0 until array.length()).mapNotNull { array.optString(it).trim().takeIf(String::isNotEmpty) }
            }.orEmpty()
            return PlanDraft(plan, notes)
        }
    }
}
