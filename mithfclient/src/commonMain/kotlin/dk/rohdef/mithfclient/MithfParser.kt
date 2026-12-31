package dk.rohdef.mithfclient

import arrow.core.Either
import arrow.core.None
import arrow.core.raise.either
import arrow.core.raise.ensure
import com.fleeksoft.ksoup.Ksoup
import dk.rohdef.rfsimplejs.ast2.statement.Declaration
import dk.rohdef.rfsimplejs.ast2.statement.Identifier
import dk.rohdef.rfsimplejs.ast2.statement.literals.StringLiteral
import dk.rohdef.rfsimplejs.grammar.JavaScriptParser
import io.github.oshai.kotlinlogging.KotlinLogging

class MithfParser {
    private val log = KotlinLogging.logger { }

    fun parseShiftplanToken(body: String): Either<Errors, String> = either {
        val scripts = Ksoup.parse(body)
            .body()
            .select("script:not([src])")

        ensure(scripts.isNotEmpty()) { Errors.NoScriptsFound }

        val tokenKey = Identifier("TOK")
        val firstToken = scripts
            .map { it.data() }
            .map {
                try {
                    JavaScriptParser().parse(it)
                } catch (e: Exception) {
                    log.error(e) { it }
                    throw e
                }
            }
            .firstNotNullOfOrNull {
                it.findFirst {
                    if (it is Declaration<*>) {
                        it.declarations.containsKey(tokenKey)
                    } else {
                        false
                    }
                }.takeIf { it.isSome() }
            } ?: None


        firstToken
            .map { it as Declaration<*> }
            .map { it.declarations[tokenKey] as StringLiteral }
            .map { it.value }
            .toEither { Errors.TokenVariableNotFound }
            .bind()
    }

    sealed interface Errors {
        object NoScriptsFound : Errors

        object TokenVariableNotFound : Errors
    }
}