package dk.rohdef.rfbpa.web

import arrow.core.Either
import arrow.core.raise.Raise
import arrow.core.raise.either
import dk.rohdef.rfbpa.web.calendar.CalendarTable
import dk.rohdef.rfbpa.web.persistance.axp.AxpHelperReferenceTable
import dk.rohdef.rfbpa.web.persistance.axp.ShiftReferenceTable
import dk.rohdef.rfbpa.web.persistance.helpers.HelpersTable
import dk.rohdef.rfbpa.web.persistance.mithf.MithfHelperReferenceTable
import dk.rohdef.rfbpa.web.persistance.mithf.MithfShiftReferenceTable
import dk.rohdef.rfbpa.web.persistance.shifts.ReferencesTable
import dk.rohdef.rfbpa.web.persistance.shifts.RegistrationsTable
import dk.rohdef.rfbpa.web.persistance.shifts.ShiftBookingsTable
import dk.rohdef.rfbpa.web.persistance.shifts.ShiftsTable
import io.github.oshai.kotlinlogging.KotlinLogging
import org.h2.tools.Server
import org.jetbrains.exposed.v1.core.Transaction
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.SchemaUtils
import org.jetbrains.exposed.v1.jdbc.transactions.suspendTransaction
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import java.sql.SQLException

object DatabaseConnection {
    val log = KotlinLogging.logger {}

    fun init() {
        log.info { "Initilizing database connection" }
        val driverClassName = "org.h2.Driver"
        val jdbcURL = "jdbc:h2:mem:rfbpa;DB_CLOSE_DELAY=-1"
        Database.connect(jdbcURL, driverClassName)
        log.debug {  "Connected to database at: $jdbcURL" }
        log.debug {  "Connected with driver: $driverClassName" }

        val h2Tcp = Server.createTcpServer(
            "-tcpAllowOthers",
        ).start()
        log.debug { "DB tcp on: ${h2Tcp.port}" }
        Runtime.getRuntime().addShutdownHook(Thread {
            log.info { "Closing DB" }
            h2Tcp.shutdown()
        })

        transaction {
            log.debug { "Creating tables" }
            SchemaUtils.create(
                CalendarTable,
                HelpersTable,
                ShiftsTable,
                ShiftBookingsTable,
                ReferencesTable,
                RegistrationsTable,
                ShiftReferenceTable,
                AxpHelperReferenceTable,
                MithfHelperReferenceTable,
                MithfShiftReferenceTable,
            )
            log.debug { "Tables created" }
        }

        log.debug { "Transaction ended" }
    }

    suspend fun <T> dbQuery(block: suspend Transaction.() -> T): T =
        suspendTransaction { block() }

    suspend fun <L, R> databaseQuery(
        errorMapper: suspend (SqlError) -> L,
        block: suspend Raise<L>.(Transaction) -> R,
    ): Either<L, R> = either {
        try {
            suspendTransaction { block(this) }
        } catch (sqlException: SQLException) {
            when (sqlException.sqlState) {
                "23505" -> SqlError.Conflict
                else -> throw sqlException
            }.let { errorMapper(it) }
                .let { raise(it)}
        }
    }

    sealed interface SqlError {
        object Conflict : SqlError
    }
}
