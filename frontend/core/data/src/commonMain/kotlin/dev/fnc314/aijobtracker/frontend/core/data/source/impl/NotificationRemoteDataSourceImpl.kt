package dev.fnc314.aijobtracker.frontend.core.data.source.impl

import dev.fnc314.aijobtracker.frontend.core.auth.AuthTokenProvider
import dev.fnc314.aijobtracker.frontend.core.data.model.DevicePlatform
import dev.fnc314.aijobtracker.frontend.core.data.model.PlatformDeviceInfo
import dev.fnc314.aijobtracker.frontend.core.data.source.NetworkDataSource
import dev.fnc314.aijobtracker.frontend.core.data.source.NotificationRemoteDataSource
import dev.fnc314.aijobtracker.frontend.core.logging.AppLogger
import dev.fnc314.aijobtracker.frontend.core.network.RemoteNetworkConfig
import io.ktor.client.plugins.ResponseException
import kotlinx.coroutines.CancellationException
import kotlinx.io.IOException
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

internal class NotificationRemoteDataSourceImpl(
    private val networkDataSource: NetworkDataSource,
    private val authTokenProvider: AuthTokenProvider? = null,
) : NotificationRemoteDataSource {

    private suspend fun headers(): Map<String, String> {
        val result = mutableMapOf<String, String>()
        val token = authTokenProvider?.getIdToken()
        if (!token.isNullOrBlank()) {
            result["Authorization"] = "Bearer $token"
        } else {
            val apiKey = RemoteNetworkConfig.apiKey
            if (!apiKey.isNullOrBlank()) {
                result[RemoteNetworkConfig.API_KEY_HEADER] = apiKey
            }
        }
        return result
    }

    private suspend fun postNotificationPayload(
        path: String,
        payload: String,
        actionLabel: String,
        logVerboseResponse: Boolean = false,
    ): Boolean {
        val url = "${RemoteNetworkConfig.baseUrl}$path"
        return try {
            if (logVerboseResponse) {
                AppLogger.d("NotificationRemoteDataSource") { "POST $url payload: $payload" }
            }
            val response = networkDataSource.postJson(url = url, jsonBody = payload, headers = headers())
            if (logVerboseResponse) {
                AppLogger.i("NotificationRemoteDataSource") { "POST $url response: $response" }
            }
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            AppLogger.e("NotificationRemoteDataSource") { "I/O error while $actionLabel: ${e.message}" }
            false
        } catch (e: ResponseException) {
            AppLogger.e("NotificationRemoteDataSource") { "HTTP error while $actionLabel: ${e.message}" }
            false
        } catch (e: IllegalStateException) {
            AppLogger.e("NotificationRemoteDataSource") { "State error while $actionLabel: ${e.message}" }
            false
        } catch (e: IllegalArgumentException) {
            AppLogger.e("NotificationRemoteDataSource") { "Argument error while $actionLabel: ${e.message}" }
            false
        }
    }

    override suspend fun registerDevice(token: String, platform: DevicePlatform, installationId: String): Boolean {
        val payload = buildJsonObject {
            put("token", token)
            put("platform", platform.name)
            put("installationId", installationId)
        }.toString()

        return postNotificationPayload(
            path = "/notifications/device/register",
            payload = payload,
            actionLabel = "registering device",
            logVerboseResponse = true,
        )
    }

    override suspend fun deregisterDevice(installationId: String): Boolean {
        val payload = buildJsonObject {
            put("installationId", installationId)
        }.toString()

        return postNotificationPayload(
            path = "/notifications/device/deregister",
            payload = payload,
            actionLabel = "deregistering device",
        )
    }

    override suspend fun sendHeartbeat(
        deviceInfo: PlatformDeviceInfo,
        targetProposalId: String?,
    ): Boolean {
        val payload = buildJsonObject {
            put("installationId", deviceInfo.installationId)
            put("platform", deviceInfo.platform.name)
            put("make", deviceInfo.make)
            put("model", deviceInfo.model)
            put("osVersion", deviceInfo.osVersion)
            put("appVersion", deviceInfo.appVersion)
            if (!targetProposalId.isNullOrBlank()) {
                put("targetProposalId", targetProposalId)
            }
        }.toString()

        return postNotificationPayload(
            path = "/notifications/device/heartbeat",
            payload = payload,
            actionLabel = "sending heartbeat",
        )
    }
}
