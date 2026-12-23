package dk.rohdef.rfbpa.web

import arrow.core.Either
import arrow.core.raise.either
import dk.rohdef.MithfSalarySystem
import dk.rohdef.helperplanning.MemorySalarySystemRepository
import dk.rohdef.helperplanning.RfbpaPrincipal
import dk.rohdef.helperplanning.SalarySystemRepository
import dk.rohdef.helperplanning.helpers.Helper
import dk.rohdef.helperplanning.helpers.HelpersRepository
import dk.rohdef.mithfclient.authentication.Credentials
import dk.rohdef.rfbpa.configuration.RfBpaConfig
import io.github.oshai.kotlinlogging.KotlinLogging

class Seeder(
    private val helperRepository: HelpersRepository,
    private val config: RfBpaConfig,
    private val mithf: SalarySystemRepository<*, Credentials>,
) {
    private val log = KotlinLogging.logger { }
    private val subject = RfbpaPrincipal.Subject("rohdef-ID-10-T")

    suspend fun users() {
        when (mithf) {
            is MithfSalarySystem -> {
                val credentials = Credentials(
                    config.mithf.username,
                    config.mithf.password,
                )

                mithf.registerCredentials(
                    subject,
                    credentials,
                )
            }

            is MemorySalarySystemRepository -> {
                val credentials = MemorySalarySystemRepository.MemorySalarySystemCredentials

                mithf.registerCredentials(
                    subject,
                    credentials,
                )
            }

            else -> throw UnsupportedOperationException("The selected salary system is not supported")
        }


    }

    suspend fun seedHelpers(): Either<SeedError, List<Helper>> = either {
        log.info { "Seeding helpers" }
        // TODO: 01/08/2024 rohdef - find better way to inject test data
        val salaryHelpers = mithf.helpers(
            subject,
        )
            .mapLeft { TODO() }
            .bind()

        salaryHelpers
            .map { it.toHelper() }
            .map { helper ->
                log.info { "Seeding helper ${helper.name}" }
                helperRepository.create(helper)
                    .mapLeft { SeedError.CannotCreateHelper(helper) }
                    .bind()
            }
    }

    sealed interface SeedError {
        data class CannotCreateHelper(
            val helper: Helper,
        ) : SeedError
    }
}