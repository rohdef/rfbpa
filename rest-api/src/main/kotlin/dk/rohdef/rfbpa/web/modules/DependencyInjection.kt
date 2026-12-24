package dk.rohdef.rfbpa.web.modules

import com.auth0.jwk.JwkProviderBuilder
import dk.rohdef.helperplanning.*
import dk.rohdef.helperplanning.helpers.HelperService
import dk.rohdef.helperplanning.helpers.HelperServiceImplementation
import dk.rohdef.helperplanning.helpers.HelpersRepository
import dk.rohdef.helperplanning.shifts.ShiftsService
import dk.rohdef.helperplanning.shifts.ShiftsServiceImplementation
import dk.rohdef.helperplanning.shifts.WeekPlanService
import dk.rohdef.helperplanning.shifts.WeekPlanServiceImplementation
import dk.rohdef.helperplanning.templates.TemplateApplier
import dk.rohdef.MithfSalarySystem
import dk.rohdef.mithfclient.MithfClient
import dk.rohdef.mithfclient.authentication.AuthenticationRepository
import dk.rohdef.mithfclient.authentication.Credentials
import dk.rohdef.mithfclient.configuration.MithfConfiguration
import dk.rohdef.mithfclient.helper.HelperReferences
import dk.rohdef.mithfclient.shift.ShiftReferences
import dk.rohdef.rfbpa.configuration.RfBpaConfig
import dk.rohdef.rfbpa.configuration.RuntimeMode
import dk.rohdef.rfbpa.web.LoggingSalarySystemRepository
import dk.rohdef.rfbpa.web.Seeder
import dk.rohdef.rfbpa.web.health.HealthService
import dk.rohdef.rfbpa.web.health.HealthServiceImplementation
import dk.rohdef.rfbpa.web.modules.dependency_injection.salary_system.memory
import dk.rohdef.rfbpa.web.modules.dependency_injection.salary_system.mithf
import dk.rohdef.rfbpa.web.persistance.helpers.DatabaseHelpers
import dk.rohdef.rfbpa.web.persistance.mithf.DatabaseMithfHelperReferences
import dk.rohdef.rfbpa.web.persistance.mithf.DatabaseMithfShiftReferences
import dk.rohdef.rfbpa.web.persistance.shifts.DatabaseShifts
import io.github.oshai.kotlinlogging.KotlinLogging
import io.ktor.client.HttpClient
import io.ktor.client.plugins.DefaultRequest
import io.ktor.client.plugins.UserAgent
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.logging.LoggingFormat
import io.ktor.client.request.header
import io.ktor.http.HttpHeaders
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.*
import kotlinx.serialization.json.Json
import org.koin.core.KoinApplication
import org.koin.core.module.Module
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.bind
import org.koin.dsl.module
import org.koin.ktor.plugin.Koin
import kotlin.time.Clock

fun KoinApplication.configuration(rfBpaConfig: RfBpaConfig): Module = module {
    single<RfBpaConfig> { rfBpaConfig }

    single<MithfConfiguration> {
        rfBpaConfig.mithf.let { MithfConfiguration(it.mithfHost) }
    }
}

fun KoinApplication.repositories(rfBpaConfig: RfBpaConfig): Module = module {
    singleOf(::DatabaseShifts) bind ShiftRepository::class
    singleOf(::MemoryWeekSynchronizationRepository) bind WeekSynchronizationRepository::class

    singleOf(::DatabaseHelpers) bind HelpersRepository::class
    singleOf(::DatabaseMithfHelperReferences) bind HelperReferences::class
    singleOf(::DatabaseMithfShiftReferences) bind ShiftReferences::class
    singleOf(AuthenticationRepository<Credentials>::InMemory) bind AuthenticationRepository::class

    when (rfBpaConfig.runtimeMode) {
        RuntimeMode.DEVELOPMENT -> memory()
        RuntimeMode.TEST -> memory()
        RuntimeMode.PRODUCTION -> mithf()
    }

    singleOf(::Seeder) bind Seeder::class
}

fun Application.dependencyInjection() {
    val log = KotlinLogging.logger {}

    val configurationRaw = environment.config.toMap()["rfbpa"]!! as Map<String, Any>
    val rfBpaConfig = RfBpaConfig.fromMap(configurationRaw)

    when (rfBpaConfig.runtimeMode) {
        RuntimeMode.DEVELOPMENT -> log.warn { "Running in development mode" }
        RuntimeMode.PRODUCTION -> log.info { "Running in production mode" }
        RuntimeMode.TEST -> log.info { "Running in test mode" }
    }

    install(Koin) {
        modules(
            module { singleOf(::HealthServiceImplementation) bind HealthService::class },

            module { single<Clock> { Clock.System } },
            module { single {
                JwkProviderBuilder(rfBpaConfig.auth.jwkEndpoint).build()
            } },
            configuration(rfBpaConfig),
            repositories(rfBpaConfig),
            module { singleOf(::HelperServiceImplementation) bind HelperService::class },
            module { singleOf(::WeekPlanServiceImplementation) bind WeekPlanService::class },
            module { singleOf(::ShiftsServiceImplementation) bind ShiftsService::class },
            module { singleOf(::TemplateApplier) bind TemplateApplier::class },
        )
    }
}
