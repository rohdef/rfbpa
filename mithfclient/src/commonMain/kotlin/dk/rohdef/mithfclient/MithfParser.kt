package dk.rohdef.mithfclient

import arrow.core.Either
import arrow.core.None
import arrow.core.raise.either
import com.fleeksoft.ksoup.Ksoup
import com.fleeksoft.ksoup.select.Elements
import dk.rohdef.rfsimplejs.ast2.Program
import dk.rohdef.rfsimplejs.ast2.statement.Declaration
import dk.rohdef.rfsimplejs.ast2.statement.Identifier
import dk.rohdef.rfsimplejs.ast2.statement.literals.StringLiteral
import dk.rohdef.rfsimplejs.grammar.JavaScriptParser

class MithfParser {
    private val jsParser = JavaScriptParser()

    fun parseShiftplanToken(body: String): Either<Unit, String> = either {
        val scripts: Elements = Ksoup.parse(body)
            .body()
            .select("script:not([src])")

        val tokenKey = Identifier("TOK")
        val firstToken = scripts
            .map { it.data() }
            .map { jsParser.parse(it) as Program }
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
            .toEither { }
            .bind()
    }
}