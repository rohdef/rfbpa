package dk.rohdef.rfbpa.web.modules.dependency_injection.salary_system

import dk.rohdef.MithfSalarySystem
import dk.rohdef.helperplanning.SalarySystemRepository
import dk.rohdef.mithfclient.MithfClient
import io.ktor.client.*
import io.ktor.client.engine.okhttp.*
import io.ktor.client.plugins.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.client.plugins.logging.LogLevel
import io.ktor.client.plugins.logging.Logging
import io.ktor.serialization.kotlinx.json.*
import kotlinx.serialization.json.Json
import org.koin.core.module.Module
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.bind

fun Module.mithf() {
    single<HttpClient> {
        HttpClient(OkHttp) {
            followRedirects = false
//            install(Logging) {
//                level = LogLevel.ALL
//            }
//            install(KtorToCurl) {
//                logger = CurlLogger.console()
//            }

            install(DefaultRequest) {
            }

            install(UserAgent) {
                agent = "RfBPA 0.1.0"
            }

//        install(HttpRequestRetry) {
//            retryIf(5) { request, response ->
//                request.method != HttpMethod.Post && response.status.value in 500..599
//            }
//            retryOnExceptionIf(5) { request, cause ->
//                if (request.method == HttpMethod.Post) {
//                    false
//                } else {
//                    when (cause) {
//                        is HttpRequestTimeoutException -> true
//                        is ConnectTimeoutException -> true
//                        is SocketTimeoutException -> true
//                        else -> false
//                    }
//                }
//            }
//            exponentialDelay()
//
//            modifyRequest { request ->
//                request.headers.append("x-retry-count", retryCount.toString())
//            }
//        }
//        install(HttpTimeout) {
//            requestTimeoutMillis = 2000
//            connectTimeoutMillis = 500
//            socketTimeoutMillis = 500
//        }

            install(ContentNegotiation) {
                json(Json {
                    ignoreUnknownKeys = true
                    isLenient = true
                })
            }
        }
    }

    singleOf(::MithfClient) bind MithfClient::class

    single<SalarySystemRepository<*, *>> { MithfSalarySystem(get(), get(), get(), get()) }
}