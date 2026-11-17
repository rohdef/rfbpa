package dk.rohdef.rfsimplejs.grammar

import arrow.core.Some
import arrow.core.none
import com.github.mpe85.grampa.createGrammar
import com.github.mpe85.grampa.grammar.AbstractGrammar
import com.github.mpe85.grampa.rule.Rule
import dk.rohdef.rfsimplejs.ast2.Declaration
import dk.rohdef.rfsimplejs.ast2.Program
import dk.rohdef.rfsimplejs.ast2.statement.*
import dk.rohdef.rfsimplejs.ast2.statement.binaryExpressions.ArithmeticExpression
import dk.rohdef.rfsimplejs.ast2.statement.binaryExpressions.BitwiseExpression
import dk.rohdef.rfsimplejs.ast2.statement.binaryExpressions.LogicExpression
import dk.rohdef.rfsimplejs.ast2.statement.literals.*
import dk.rohdef.rfsimplejs.ast2.statement.literals.Boolean
import dk.rohdef.rfsimplejs.ast2.statement.logic.*
import dk.rohdef.rfsimplejs.grammar.literal.LiteralGrammar
import dk.rohdef.rfsimplejs.grammar.literal.NumberGrammar
import dk.rohdef.rfsimplejs.grammar.literal.RegexGrammar
import dk.rohdef.rfsimplejs.grammar.literal.StringGrammar

open class JavaScriptGrammar : AbstractGrammar<Statement>() {
    private val numberGrammar = NumberGrammar::class.createGrammar()
    private val stringGrammar = StringGrammar::class.createGrammar()
    private val regexGrammar = RegexGrammar::class.createGrammar()
    private val identifierGrammar = IdentifierGrammar::class.createGrammar()
    private val literalGrammar = LiteralGrammar::class.createGrammar(
        numberGrammar,
        stringGrammar,
        regexGrammar,
    )

    override fun start(): Rule<Statement> = program() + eoi()

    open fun program(): Rule<Statement> = sequence(
        zeroOrMore(ignorable()),
        push { BlockStatement() },
        topLevel(),
        push {
            require(it.stack.size == 1)
            val blockStatement = pop(it) as BlockStatement
            Program(blockStatement.statements)
        }
    )

    open fun topLevel(): Rule<Statement> = sequence(
        optional(statementList()),
        zeroOrMore(ignorable()),
    )

    open fun statementList(): Rule<Statement> = sequence(
        topLevelItem(),
        zeroOrMore(
            choice(
                sequence(
                    codeSeparator(),
                    zeroOrMore(ignorable()),
                    topLevelItem(),
                ),
                sequence(
                    semiColon,
                    zeroOrMore(ignorable()),
                ),
            ),
        ),
        optional(semiColon),
    )

    open fun topLevelItem(): Rule<Statement> = choice(
        blockEndedTopLevelItem(),
        simpleTopLevelItem(),
        blockStatementItem(),
    )

    open fun blockEndedTopLevelItem(): Rule<Statement> = sequence(
        blockEndedStatement(),
        push {
            val statement = pop(it)
            val blockStatment = pop(it) as BlockStatement

            blockStatment.withStatement(statement)
        },
        zeroOrMore(
            sequence(
                zeroOrMore(sameLineWhitespace()),
                testNot(choice(semiColon, lf(), cr(), rightCurlyBracket, eoi())),
                topLevelItem(),
            ),
        ),
    )

    open fun simpleTopLevelItem(): Rule<Statement> = sequence(
        simpleStatement(),
        push {
            val statement = pop(it)
            val blockStatment = pop(it) as BlockStatement

            blockStatment.withStatement(statement)
        },
    )

    open fun blockStatementItem(): Rule<Statement> = sequence(
        blockStatement(),
        push {
            val statement = pop(it)
            val blockStatment = pop(it) as BlockStatement

            blockStatment.withStatement(statement)
        },
        zeroOrMore(
            sequence(
                zeroOrMore(sameLineWhitespace()),
                testNot(choice(semiColon, lf(), cr(), rightCurlyBracket, eoi())),
                topLevelItem(),
            ),
        ),
    )

    open fun blockEndedStatement(): Rule<Statement> = choice(
        functionDeclaration(),
        ifStatement(),
        forInStatement(),
        forStatement(),
        whileStatement(),
        switchStatement(),
        tryCatchStatement(),
    )

    open fun simpleStatement(): Rule<Statement> = choice(
        declaration(),
        assignment(),
        breakStatement(),
        continueStatement(),
        expression(),
    )

    open fun statement(): Rule<Statement> = sequence(
        choice(
            blockEndedStatement(),
            simpleStatement(),
            blockStatement(),
        ),
        zeroOrMore(sameLineWhitespace()),
    )

    open fun breakStatement(): Rule<Statement> = sequence(
        string("break"),
        push { Break },
    )

    open fun continueStatement(): Rule<Statement> = sequence(
        string("continue"),
        push { Continue },
    )

    open fun assignment(): Rule<Statement> = sequence(
        primaryExpression(),
        zeroOrMore(sameLineWhitespace()),
        choice(
            assignmentFactory(string("+=")) { target, expr -> ArithmeticExpression.Addition(target, expr) },
            assignmentFactory(string("-=")) { target, expr -> ArithmeticExpression.Subtraction(target, expr) },
            assignmentFactory(string("*=")) { target, expr -> ArithmeticExpression.Multiplication(target, expr) },
            assignmentFactory(string("/=")) { target, expr -> ArithmeticExpression.Division(target, expr) },
            assignmentFactory(string("%=")) { target, expr -> ArithmeticExpression.Modulo(target, expr) },
            assignmentFactory(sequence(equalChar, testNot(choice(equalChar, char('>'))))) { _, expr -> expr },
        ),
    )

    open fun assignmentFactory(
        operator: Rule<Statement>,
        valueTransformer: (Expression, Expression) -> Expression,
    ): Rule<Statement> = sequence(
        operator,
        zeroOrMore(whitespace()),
        choice(
            assignment(),
            expression(),
        ),
        zeroOrMore(whitespace()),
        push {
            val expression = pop(it) as Expression
            val target = pop(it) as Expression

            Assignment(target, valueTransformer(target, expression))
        },
    )

    open fun ifStatement(): Rule<Statement> = sequence(
        string("if"),
        zeroOrMore(whitespace()),

        leftParenthesis,
        zeroOrMore(whitespace()),
        expression(),
        zeroOrMore(whitespace()),
        rightParenthesis,
        zeroOrMore(whitespace()),

        choice(
            blockStatement(),
            statement(),
        ),

        choice(
            sequence(
                zeroOrMore(ignorable()),
                string("else"),
                zeroOrMore(whitespace()),
                choice(
                    blockStatement(),
                    statement(),
                ),
                zeroOrMore(whitespace()),
                push {
                    val elseAction = pop(it)
                    val thenAction = pop(it)
                    val condition = pop(it) as Expression

                    IfStatement(condition, thenAction, elseAction)
                },
            ),

            push {
                val then = pop(it)
                val condition = pop(it) as Expression

                IfStatement(condition, then)
            },
        ),
    )

    open fun forInStatement(): Rule<Statement> = sequence(
        string("for"),
        zeroOrMore(whitespace()),

        leftParenthesis,
        zeroOrMore(whitespace()),

        forInVariable(),

        oneOrMore(whitespace()),
        string("in"),
        testNot(identifierGrammar.identifierChars()),
        zeroOrMore(whitespace()),

        expression(),
        zeroOrMore(whitespace()),

        rightParenthesis,
        zeroOrMore(whitespace()),

        choice(
            blockStatement(),
            statement(),
        ),

        push {
            val action = pop(it)
            val expression = pop(it) as Expression
            val variable = pop(it)

            ForInStatement(variable, expression, action)
        },
    )

    open fun forInVariable(): Rule<Statement> = choice(
        sequence(
            string("var"),
            oneOrMore(whitespace()),
            identifierGrammar.start(),
            push {
                val identifier = pop(it) as Identifier
                Declaration.Variable(identifier to Undefined)
            },
        ),
        sequence(
            string("let"),
            oneOrMore(whitespace()),
            identifierGrammar.start(),
            push {
                val identifier = pop(it) as Identifier
                Declaration.Let(identifier to Undefined)
            },
        ),
        sequence(
            string("const"),
            oneOrMore(whitespace()),
            identifierGrammar.start(),
            push {
                val identifier = pop(it) as Identifier
                Declaration.Constant(identifier to Undefined)
            },
        ),
        identifierGrammar.start(),
    )

    open fun forStatements(): Rule<Statement> = choice(
        sequence(
            statement(),
            optional(
                sequence(
                    push {
                        val first = pop(it)
                        BlockStatement(first)
                    },
                    oneOrMore(
                        sequence(
                            zeroOrMore(whitespace()),
                            comma,
                            zeroOrMore(whitespace()),
                            statement(),
                            push {
                                val next = pop(it)
                                val block = pop(it) as BlockStatement
                                block.withStatement(next)
                            },
                        ),
                    ),
                ),
            ),
        ),
        push { BlockStatement() },
    )

    open fun forStatement() = sequence(
        string("for"),
        zeroOrMore(whitespace()),

        leftParenthesis,

        zeroOrMore(whitespace()),
        forStatements(),
        zeroOrMore(whitespace()),

        semiColon,

        zeroOrMore(whitespace()),
        choice(
            expression(),
            push { Boolean.True },
        ),
        zeroOrMore(whitespace()),

        semiColon,

        zeroOrMore(whitespace()),
        forStatements(),
        zeroOrMore(whitespace()),

        rightParenthesis,
        zeroOrMore(whitespace()),

        choice(
            blockStatement(),
            statement(),
        ),

        push {
            val action = pop(it)
            val update = pop(it)
            val condition = pop(it) as Expression
            val initialization = pop(it)

            ForStatement(initialization, condition, update, action)
        },
    )

    open fun whileStatement(): Rule<Statement> = sequence(
        string("while"),
        zeroOrMore(whitespace()),

        leftParenthesis,
        zeroOrMore(whitespace()),
        expression(),
        zeroOrMore(whitespace()),
        rightParenthesis,
        zeroOrMore(whitespace()),

        choice(
            blockStatement(),
            statement(),
        ),
        zeroOrMore(whitespace()),

        push {
            val action = pop(it)
            val condition = pop(it) as Expression

            WhileStatement(condition, action)
        },
    )

    open fun switchStatement(): Rule<Statement> = sequence(
        string("switch"),

        zeroOrMore(whitespace()),
        leftParenthesis,
        zeroOrMore(whitespace()),

        expression(),

        zeroOrMore(whitespace()),
        rightParenthesis,
        zeroOrMore(whitespace()),

        leftCurlyBracket,
        zeroOrMore(ignorable()),

        push {
            val subject = pop(it) as Expression
            Switch(subject, emptyList())
        },
        zeroOrMore(
            switchCase(),
        ),

        zeroOrMore(ignorable()),
        rightCurlyBracket,
    )

    open fun switchCase(): Rule<Statement> = sequence(
        choice(
            matchCase(),
            defaultCase(),
        ),
        zeroOrMore(ignorable()),
    )

    open fun matchCase(): Rule<Statement> = sequence(
        string("case"),
        choice(
            oneOrMore(whitespace()),
            test(leftParenthesis),
        ),

        expression(),
        zeroOrMore(whitespace()),
        colon,
        zeroOrMore(ignorable()),

        push { BlockStatement() },
        switchCaseBody(),

        push {
            val body = pop(it) as BlockStatement
            val match = pop(it) as Expression
            val switch = pop(it) as Switch
            switch.withCase(SwitchCase.Match(match, body))
        },
    )

    open fun defaultCase(): Rule<Statement> = sequence(
        string("default"),
        zeroOrMore(whitespace()),
        colon,
        zeroOrMore(ignorable()),

        push { BlockStatement() },
        switchCaseBody(),

        push {
            val body = pop(it) as BlockStatement
            val switch = pop(it) as Switch
            switch.withCase(SwitchCase.Default(body))
        },
    )

    open fun switchCaseBody(): Rule<Statement> = sequence(
        optional(
            sequence(
                switchCaseItem(),
                zeroOrMore(
                    choice(
                        sequence(
                            codeSeparator(),
                            zeroOrMore(ignorable()),
                            switchCaseItem(),
                        ),
                        sequence(
                            semiColon,
                            zeroOrMore(ignorable()),
                        ),
                    ),
                ),
                optional(semiColon),
            ),
        ),
        zeroOrMore(ignorable()),
    )

    open fun switchCaseItem(): Rule<Statement> = sequence(
        testNot(switchCaseTerminator()),
        topLevelItem(),
    )

    open fun switchCaseTerminator(): Rule<Statement> = choice(
        sequence(
            string("case"),
            choice(
                oneOrMore(whitespace()),
                test(leftParenthesis),
            ),
        ),
        sequence(string("default"), zeroOrMore(whitespace()), colon),
        rightCurlyBracket,
    )

    open fun tryCatchStatement(): Rule<Statement> = sequence(
        string("try"),
        zeroOrMore(whitespace()),
        blockStatement(),
        zeroOrMore(whitespace()),
        choice(
            tryCatchWithParameterAndFinally(),
            tryCatchWithoutParameterAndFinally(),
            tryCatchWithParameter(),
            tryCatchWithoutParameter(),
            tryFinally(),
        ),
    )

    open fun tryCatchWithParameterAndFinally(): Rule<Statement> = sequence(
        string("catch"),
        zeroOrMore(whitespace()),
        leftParenthesis,
        zeroOrMore(whitespace()),
        identifierGrammar.start(),
        zeroOrMore(whitespace()),
        rightParenthesis,
        zeroOrMore(whitespace()),
        blockStatement(),
        zeroOrMore(whitespace()),
        string("finally"),
        zeroOrMore(whitespace()),
        blockStatement(),
        push {
            val finallyBlock = pop(it) as BlockStatement
            val catchBlock = pop(it) as BlockStatement
            val catchParam = pop(it) as Identifier
            val tryBlock = pop(it) as BlockStatement
            TryCatch(tryBlock, Some(catchParam), catchBlock, finallyBlock)
        },
    )

    open fun tryCatchWithoutParameterAndFinally(): Rule<Statement> = sequence(
        string("catch"),
        zeroOrMore(whitespace()),
        blockStatement(),
        zeroOrMore(whitespace()),
        string("finally"),
        zeroOrMore(whitespace()),
        blockStatement(),
        push {
            val finallyBlock = pop(it) as BlockStatement
            val catchBlock = pop(it) as BlockStatement
            val tryBlock = pop(it) as BlockStatement
            TryCatch(tryBlock, none(), catchBlock, finallyBlock)
        },
    )

    open fun tryCatchWithParameter(): Rule<Statement> = sequence(
        string("catch"),
        zeroOrMore(whitespace()),
        leftParenthesis,
        zeroOrMore(whitespace()),
        identifierGrammar.start(),
        zeroOrMore(whitespace()),
        rightParenthesis,
        zeroOrMore(whitespace()),
        blockStatement(),
        push {
            val catchBlock = pop(it) as BlockStatement
            val catchParam = pop(it) as Identifier
            val tryBlock = pop(it) as BlockStatement
            TryCatch(tryBlock, catchParam, catchBlock)
        },
    )

    open fun tryCatchWithoutParameter(): Rule<Statement> = sequence(
        string("catch"),
        zeroOrMore(whitespace()),
        blockStatement(),
        push {
            val catchBlock = pop(it) as BlockStatement
            val tryBlock = pop(it) as BlockStatement
            TryCatch(tryBlock, catchBlock)
        },
    )

    open fun tryFinally(): Rule<Statement> = sequence(
        string("finally"),
        zeroOrMore(whitespace()),
        blockStatement(),
        push {
            val finallyBlock = pop(it) as BlockStatement
            val tryBlock = pop(it) as BlockStatement
            TryCatch(tryBlock = tryBlock, finallyBlock = finallyBlock)
        },
    )
    open fun lambdaExpression(): Rule<Statement> = sequence(
        choice(
            lambdaParenthesizedParameters(),
            lambdaSingleIdentifierParameter(),
        ),
        zeroOrMore(whitespace()),
        string("=>"),
        zeroOrMore(whitespace()),
        choice(
            blockStatement(),
            lambdaExpressionBody(),
        ),
        push {
            val body = pop(it) as BlockStatement
            val parameters = pop(it) as FunctionExpression.Parameters
            FunctionExpression(parameters, body)
        },
    )

    open fun lambdaSingleIdentifierParameter(): Rule<Statement> = sequence(
        identifierGrammar.start(),
        push {
            val identifier = pop(it) as Identifier
            FunctionExpression.Parameters().withParameter(identifier)
        },
    )

    open fun lambdaExpressionBody(): Rule<Statement> = sequence(
        expression(),
        push {
            val expression = pop(it) as Expression
            BlockStatement(Return.Expression(expression))
        },
    )

    open fun lambdaParenthesizedParameters(): Rule<Statement> = functionParameters()

    open fun functionDeclaration(): Rule<Statement> = sequence(
        string("function"),
        oneOrMore(whitespace()),
        identifierGrammar.start(),
        zeroOrMore(whitespace()),

        functionParameters(),
        blockStatement(),

        push {
            val blockStatement = pop(it) as BlockStatement
            val parameters = pop(it) as FunctionExpression.Parameters
            val identifier = pop(it) as Identifier

            Declaration.Variable(
                identifier to FunctionExpression(
                    parameters,
                    blockStatement,
                )
            )
        }
    )

    open fun functionExpression(): Rule<Statement> = sequence(
        string("function"),
        zeroOrMore(whitespace()),
        optional(
            sequence(
                identifierGrammar.start(),
                action { pop(it); true },
                zeroOrMore(whitespace()),
            ),
        ),

        functionParameters(),
        blockStatement(),

        push {
            val blockStatement = pop(it) as BlockStatement
            val parameters = pop(it) as FunctionExpression.Parameters

            FunctionExpression(
                parameters,
                blockStatement,
            )
        }
    )

    open fun functionParameters(): Rule<Statement> = sequence(
        leftParenthesis,
        push { FunctionExpression.Parameters() },
        zeroOrMore(whitespace()),
        optional(
            sequence(
                functionParameter(),

                zeroOrMore(
                    sequence(
                        comma,
                        zeroOrMore(whitespace()),
                        functionParameter(),
                    )
                ),
            )
        ),
        rightParenthesis,
        zeroOrMore(whitespace()),
    )

    open fun functionParameter(): Rule<Statement> = choice(
        functionArrayDestructureParameter(),
        functionObjectDestructureParameter(),
        functionIdentifierParameter(),
    )

    open fun functionIdentifierParameter(): Rule<Statement> = sequence(
        identifierGrammar.start(),
        zeroOrMore(whitespace()),
        choice(
            sequence(
                equalChar,
                zeroOrMore(whitespace()),
                expression(),
                zeroOrMore(whitespace()),

                push {
                    val expression = pop(it) as Expression
                    val identifier = pop(it) as Identifier
                    val parameters = pop(it) as FunctionExpression.Parameters

                    parameters.withParameter(identifier, expression)
                },
            ),

            push {
                val identifier = pop(it) as Identifier
                val parameters = pop(it) as FunctionExpression.Parameters

                parameters.withParameter(identifier)
            },
        ),
    )

    open fun functionArrayDestructureParameter(): Rule<Statement> = sequence(
        functionArrayDestructureParameter2(),

        push {
            val parameter = pop(it) as FunctionExpression.Parameter.ArrayDestructure
            val parameters = pop(it) as FunctionExpression.Parameters

            parameters.withParameter(parameter)
        },
    )

    open fun functionArrayDestructureParameter2(): Rule<Statement> = sequence(
        leftSquareBracket,

        push { FunctionExpression.Parameter.ArrayDestructure() },

        zeroOrMore(whitespace()),
        optional(arrayDestructureElements()),

        rightSquareBracket,
    )

    open fun arrayDestructureElements(): Rule<Statement> = sequence(
        arrayDestructureElement(),
        zeroOrMore(
            sequence(
                comma,
                zeroOrMore(whitespace()),
                arrayDestructureElement()
            ),
        ),
    )

    open fun arrayDestructureElement(): Rule<Statement> = sequence(
        identifierGrammar.start(),
        zeroOrMore(whitespace()),

        choice(
            sequence(
                equalChar,
                zeroOrMore(whitespace()),
                choice(
                    functionArrayDestructureParameter2(),
                    functionObjectDestructureParameter2(),
                    primaryExpression(),
                ),
                zeroOrMore(whitespace()),

                push {
                    val value = pop(it) as Expression
                    val element = pop(it) as Identifier
                    val parameter = pop(it) as FunctionExpression.Parameter.ArrayDestructure

                    parameter.withElement(FunctionExpression.Parameter.IdentifierParameter(element, value))
                },
            ),

            push {
                val element = pop(it) as Identifier
                val parameter = pop(it) as FunctionExpression.Parameter.ArrayDestructure

                parameter.withElement(FunctionExpression.Parameter.IdentifierParameter(element))
            },
        ),
    )

    open fun functionObjectDestructureParameter(): Rule<Statement> = sequence(
        functionObjectDestructureParameter2(),

        push {
            val parameter = pop(it) as FunctionExpression.Parameter.ObjectDestructure
            val parameters = pop(it) as FunctionExpression.Parameters

            parameters.withParameter(parameter)
        },
    )

    open fun functionObjectDestructureParameter2(): Rule<Statement> = sequence(
        leftCurlyBracket,

        push { FunctionExpression.Parameter.ObjectDestructure() },

        zeroOrMore(whitespace()),
        optional(objectDestructureElements()),

        rightCurlyBracket,
    )

    open fun objectDestructureElements(): Rule<Statement> = sequence(
        objectDestructureElement(),
        zeroOrMore(
            sequence(
                comma,
                zeroOrMore(whitespace()),
                objectDestructureElement()
            ),
        ),
    )

    open fun objectDestructureElement(): Rule<Statement> = sequence(
        identifierGrammar.start(),
        zeroOrMore(whitespace()),
        choice(
            sequence(
                equalChar,
                zeroOrMore(whitespace()),
                choice(
                    functionArrayDestructureParameter2(),
                    functionObjectDestructureParameter2(),
                    primaryExpression(),
                ),
                zeroOrMore(whitespace()),

                push {
                    val value = pop(it) as Expression
                    val element = pop(it) as Identifier
                    val parameter = pop(it) as FunctionExpression.Parameter.ObjectDestructure

                    parameter.withProperty(FunctionExpression.Parameter.IdentifierParameter(element, value))
                }
            ),

            push {
                val element = pop(it) as Identifier
                val parameter = pop(it) as FunctionExpression.Parameter.ObjectDestructure

                parameter.withProperty(FunctionExpression.Parameter.IdentifierParameter(element))
            },
        ),
    )

    open fun blockStatement(): Rule<Statement> = sequence(
        leftCurlyBracket,
        zeroOrMore(ignorable()),
        push { BlockStatement() },
        topLevel(),
        rightCurlyBracket,
    )

    open fun expression(): Rule<Statement> = sequence(
        choice(
            returnExpression(),
            lambdaExpression(),
            functionExpression(),
            assignment(),
            logicDisjunctionExpression(),
        ),
        optional(postfixExpression()),
        zeroOrMore(ternaryExpression()),
    )

    open fun returnExpression(): Rule<Statement> = sequence(
        string("return"),
        testNot(identifierGrammar.identifierChars()),
        choice(
            sequence(
                zeroOrMore(sameLineWhitespace()),
                testNot(choice(semiColon, lf(), cr(), rightCurlyBracket, eoi())),
                expression(),
                push {
                    val expression = pop(it) as Expression
                    Return.Expression(expression)
                },
            ),
            push { Return.Void },
        ),
    )

    open fun primaryExpression(): Rule<Statement> = sequence(
        choice(
            enclosedExpression(),
            keywordPrefixExpression(),
            literal(),
            prefixExpression(),
        ),
        zeroOrMore(continuation()),
    )

    open fun enclosedExpression(): Rule<Statement> = sequence(
        leftParenthesis,
        zeroOrMore(whitespace()),
        expression(),
        zeroOrMore(whitespace()),
        rightParenthesis,

        push {
            val expression = pop(it) as Expression
            EnclosedExpression(expression)
        }
    )

    open fun literal() = choice(
        literalGrammar.start(),
        identifierGrammar.start(),
        syntaticLiteral(),
    )

    open fun keywordPrefixExpression(): Rule<Statement> = choice(
        keywordPrefixFactory(string("typeof ")) { expression -> PrefixExpression.TypeOf(expression) },
        keywordPrefixFactory(string("delete ")) { expression -> PrefixExpression.Delete(expression) },
        keywordPrefixFactory(string("new ")) { expression -> PrefixExpression.New(expression) },
        keywordPrefixFactory(string("void ")) { expression -> PrefixExpression.Void(expression) },
        keywordPrefixFactory(string("await ")) { expression -> PrefixExpression.Await(expression) },
    )

    open fun prefixExpression(): Rule<Statement> = choice(
        prefixFactory(string("++")) { expression -> PrefixExpression.Increment(expression) },
        prefixFactory(string("--")) { expression -> PrefixExpression.Decrement(expression) },
        prefixFactory(exclamation) { expression -> PrefixExpression.Not(expression) },
        prefixFactory(tilde) { expression -> PrefixExpression.BitwiseNot(expression) },
        prefixFactory(plus) { expression -> PrefixExpression.Plus(expression) },
        prefixFactory(minus) { expression -> PrefixExpression.Minus(expression) },
    )

    open fun postfixExpression(): Rule<Statement> = choice(
        postfixFactory(string("++")) { expression -> PostfixExpression.Increment(expression) },
        postfixFactory(string("--")) { expression -> PostfixExpression.Decrement(expression) },
    )

    open fun keywordPrefixFactory(
        matcher: Rule<Statement>,
        prefixExpression: (Expression) -> Expression
    ): Rule<Statement> =
        sequence(
            matcher,
            zeroOrMore(whitespace()),
            expression(),
            push {
                val expression = pop(it) as Expression
                prefixExpression(expression)
            }
        )

    open fun prefixFactory(matcher: Rule<Statement>, prefixExpression: (Expression) -> Expression): Rule<Statement> =
        sequence(
            matcher,
            zeroOrMore(whitespace()),
            primaryExpression(),
            push {
                val expression = pop(it) as Expression
                prefixExpression(expression)
            }
        )

    open fun postfixFactory(matcher: Rule<Statement>, prefixExpression: (Expression) -> Expression): Rule<Statement> =
        sequence(
            zeroOrMore(whitespace()),
            matcher,
            push {
                val expression = pop(it) as Expression
                prefixExpression(expression)
            }
        )

    open fun logicComparison(): Rule<Statement> = sequence(
        bitwiseShiftExpression(),
        zeroOrMore(
            choice(
                comparisonFactory("===") { left, right -> LogicExpression.NonCoercingEquals(left, right) },
                comparisonFactory("!==") { left, right -> PrefixExpression.Not(LogicExpression.NonCoercingEquals(left, right)) },
                comparisonFactory("==") { left, right -> LogicExpression.Equals(left, right) },
                comparisonFactory("!=") { left, right -> PrefixExpression.Not(LogicExpression.Equals(left, right)) },
                comparisonFactory("<=") { left, right -> LogicExpression.LessThanOrEqual(left, right) },
                comparisonFactory(">=") { left, right -> LogicExpression.GreaterThanOrEqual(left, right) },
                comparisonFactory("<") { left, right -> LogicExpression.LessThan(left, right) },
                comparisonFactory(">") { left, right -> LogicExpression.GreaterThan(left, right) },
            ),
        ),
    )

    open fun comparisonFactory(
        pattern: String,
        binaryExpression: (Expression, Expression) -> Statement,
    ): Rule<Statement> = sequence(
        zeroOrMore(sameLineWhitespace()),
        string(pattern),
        zeroOrMore(whitespace()),
        bitwiseShiftExpression(),
        zeroOrMore(sameLineWhitespace()),
        push {
            val right = pop(it) as Expression
            val left = pop(it) as Expression
            binaryExpression(left, right)
        },
    )

    open fun bitwiseShiftExpression(): Rule<Statement> = sequence(
        additativeExpression(),
        zeroOrMore(
            choice(
                bitwiseShiftFactory(">>>") { left, right -> BitwiseExpression.UnsignedRightShift(left, right) },
                bitwiseShiftFactory(">>") { left, right -> BitwiseExpression.RightShift(left, right) },
                bitwiseShiftFactory("<<") { left, right -> BitwiseExpression.LeftShift(left, right) },
            ),
        ),
    )

    open fun bitwiseShiftFactory(
        operator: String,
        binaryExpression: (Expression, Expression) -> Statement,
    ): Rule<Statement> = sequence(
        zeroOrMore(sameLineWhitespace()),
        string(operator),
        testNot(char('=')),
        zeroOrMore(whitespace()),
        additativeExpression(),
        zeroOrMore(sameLineWhitespace()),
        push {
            val right = pop(it) as Expression
            val left = pop(it) as Expression
            binaryExpression(left, right)
        },
    )

    open fun logicalConjunctionExpression(): Rule<Statement> = sequence(
        bitwiseOrExpression(),
        zeroOrMore(
            sequence(
                zeroOrMore(whitespace()),
                string("&&"),
                zeroOrMore(whitespace()),
                bitwiseOrExpression(),
                zeroOrMore(sameLineWhitespace()),
                push {
                    val right = pop(it) as Expression
                    val left = pop(it) as Expression
                    LogicExpression.LogicalAnd(left, right)
                },
            ),
        ),
    )

    open fun bitwiseOrExpression(): Rule<Statement> = sequence(
        bitwiseXorExpression(),
        zeroOrMore(
            sequence(
                zeroOrMore(sameLineWhitespace()),
                char('|'),
                testNot(choice(char('|'), char('='))),
                zeroOrMore(whitespace()),
                bitwiseXorExpression(),
                zeroOrMore(sameLineWhitespace()),
                push {
                    val right = pop(it) as Expression
                    val left = pop(it) as Expression
                    BitwiseExpression.Or(left, right)
                },
            ),
        ),
    )

    open fun bitwiseXorExpression(): Rule<Statement> = sequence(
        bitwiseAndExpression(),
        zeroOrMore(
            sequence(
                zeroOrMore(sameLineWhitespace()),
                char('^'),
                testNot(char('=')),
                zeroOrMore(whitespace()),
                bitwiseAndExpression(),
                zeroOrMore(sameLineWhitespace()),
                push {
                    val right = pop(it) as Expression
                    val left = pop(it) as Expression
                    BitwiseExpression.Xor(left, right)
                },
            ),
        ),
    )

    open fun bitwiseAndExpression(): Rule<Statement> = sequence(
        logicComparison(),
        zeroOrMore(
            sequence(
                zeroOrMore(sameLineWhitespace()),
                char('&'),
                testNot(choice(char('&'), char('='))),
                zeroOrMore(whitespace()),
                logicComparison(),
                zeroOrMore(sameLineWhitespace()),
                push {
                    val right = pop(it) as Expression
                    val left = pop(it) as Expression
                    BitwiseExpression.And(left, right)
                },
            ),
        ),
    )

    open fun additativeExpression(): Rule<Statement> = sequence(
        multiplicativeExpression(),
        zeroOrMore(
            choice(
                additativeFactory(plus) { left, right -> ArithmeticExpression.Addition(left, right) },
                additativeFactory(minus) { left, right -> ArithmeticExpression.Subtraction(left, right) },
            ),
        ),
    )

    open fun additativeFactory(
        matcher: Rule<Statement>,
        binaryExpression: (Expression, Expression) -> Statement,
    ): Rule<Statement> = sequence(
        zeroOrMore(whitespace()),
        matcher,
        zeroOrMore(whitespace()),
        multiplicativeExpression(),
        zeroOrMore(sameLineWhitespace()),
        push {
            val right = pop(it) as Expression
            val left = pop(it) as Expression
            binaryExpression(left, right)
        },
    )

    open fun logicDisjunctionExpression(): Rule<Statement> = sequence(
        logicalConjunctionExpression(),
        zeroOrMore(
            sequence(
                zeroOrMore(whitespace()),
                string("||"),
                zeroOrMore(whitespace()),
                logicalConjunctionExpression(),
                zeroOrMore(sameLineWhitespace()),
                push {
                    val right = pop(it) as Expression
                    val left = pop(it) as Expression
                    LogicExpression.LogicalOr(left, right)
                },
            ),
        ),
    )

    open fun multiplicativeExpression(): Rule<Statement> = sequence(
        primaryExpression(),
        zeroOrMore(
            choice(
                multiplicativeFactory(star) { left, right -> ArithmeticExpression.Multiplication(left, right) },
                multiplicativeFactory(slash) { left, right -> ArithmeticExpression.Division(left, right) },
                multiplicativeFactory(percent) { left, right -> ArithmeticExpression.Modulo(left, right) },
            ),
        ),
    )

    open fun multiplicativeFactory(
        matcher: Rule<Statement>,
        binaryExpression: (Expression, Expression) -> Statement,
    ): Rule<Statement> = sequence(
        zeroOrMore(sameLineWhitespace()),
        matcher,
        zeroOrMore(whitespace()),
        primaryExpression(),
        zeroOrMore(sameLineWhitespace()),
        push {
            val right = pop(it) as Expression
            val left = pop(it) as Expression
            binaryExpression(left, right)
        },
    )

    open fun continuation(): Rule<Statement> = choice(
        asFunctionCall(),
        asArrayReference(),
        asChainedCall(),
    )

    open fun asChainedCall(): Rule<Statement> = sequence(
        zeroOrMore(whitespace()),
        period,
        zeroOrMore(whitespace()),
        literal(),
        zeroOrMore(continuation()),
        zeroOrMore(sameLineWhitespace()),
        push {
            val right = pop(it) as Expression
            val left = pop(it) as Expression
            ChainedCall(left, right)
        },
    )

    open fun asArrayReference(): Rule<Statement> = sequence(
        zeroOrMore(sameLineWhitespace()),
        leftSquareBracket,
        zeroOrMore(whitespace()),
        expression(),
        zeroOrMore(whitespace()),
        rightSquareBracket,
        push {
            val reference = pop(it) as Expression
            val array = pop(it) as Expression
            ArrayReference(array, reference)
        },
    )

    open fun asFunctionCall(): Rule<Statement> = sequence(
        zeroOrMore(sameLineWhitespace()),
        leftParenthesis,
        zeroOrMore(whitespace()),
        push {
            val expression = pop(it) as Expression
            FunctionCall(expression)
        },
        optional(
            sequence(
                expression(),
                zeroOrMore(sameLineWhitespace()),
                push {
                    val parameter = pop(it) as Expression
                    val functionCall = pop(it) as FunctionCall
                    functionCall.withParameters(parameter)
                },
                zeroOrMore(
                    sequence(
                        comma,
                        zeroOrMore(whitespace()),
                        expression(),
                        zeroOrMore(sameLineWhitespace()),
                        push {
                            val parameter = pop(it) as Expression
                            val functionCall = pop(it) as FunctionCall
                            functionCall.withParameters(parameter)
                        },
                    ),
                ),
            ),
        ),
        zeroOrMore(whitespace()),
        rightParenthesis,
    )

    open fun syntaticLiteral(): Rule<Statement> = choice(
        objectLiteral(),
        array(),
        templateLiteral(),
    )

    open fun templateLiteral(): Rule<Statement> = sequence(
        char('`'),
        push { TemplateLiteral() },
        zeroOrMore(
            templateLiteralPart(),
        ),
        char('`'),
    )

    open fun templateLiteralPart(): Rule<Statement> = choice(
        templateLiteralExpression(),
        templateLiteralString(),
    )

    open fun templateLiteralExpression(): Rule<Statement> = sequence(
        string("\${"),
        zeroOrMore(whitespace()),
        expression(),
        zeroOrMore(whitespace()),
        char('}'),
        push {
            val expression = pop(it) as Expression
            val templateLiteral = pop(it) as TemplateLiteral
            templateLiteral.withPart(TemplateLiteral.TemplateLiteralPart.ExpressionPart(expression))
        },
    )

    open fun templateLiteralString(): Rule<Statement> = sequence(
        oneOrMore(
            choice(
                char('\\') + char('`'),
                char('\\') + char('$'),
                char('\\') + char('\\'),
                sequence(
                    testNot(char('`')),
                    testNot(string("\${")),
                    anyChar(),
                ),
            ),
        ),
        push {
            val text = it.previousMatch!!.toString()
            val templateLiteral = pop(it) as TemplateLiteral
            templateLiteral.withPart(TemplateLiteral.TemplateLiteralPart.StringPart(text))
        },
    )

    open fun objectLiteral() = sequence(
        leftCurlyBracket,
        push { ObjectLiteral() },
        optional(
            sequence(
                objectProperty(),
                zeroOrMore(
                    sequence(
                        zeroOrMore(whitespace()),
                        comma,
                        objectProperty(),
                    ),
                ),
                zeroOrMore(whitespace()),
                optional(
                    sequence(
                        comma,
                        zeroOrMore(whitespace()),
                    ),
                ),
            )
        ),
        rightCurlyBracket,
    )

    open fun objectProperty() = sequence(
        zeroOrMore(whitespace()),
        objectPropertyKey(),
        zeroOrMore(whitespace()),
        colon,
        zeroOrMore(whitespace()),
        expression(),
        push {
            val expression = pop(it) as Expression
            val key = pop(it) as Expression
            val objectLiteral = pop(it) as ObjectLiteral
            objectLiteral.withProperty(key, expression)
        },
    )

    open fun objectPropertyKey(): Rule<Statement> = choice(
        stringGrammar.start(),
        numberGrammar.start(),
        literalGrammar.nullLiteral(),
        literalGrammar.booleanLiteral(),
        literalGrammar.undefinedLiteral(),
        identifierGrammar.start(),
    )

    open fun array() = sequence(
        leftSquareBracket,
        push { ArrayLiteral() },
        optional(
            sequence(
                zeroOrMore(whitespace()),
                expression(),
                push {
                    val expression = pop(it) as Expression
                    val array = pop(it) as ArrayLiteral
                    array.withExpression(expression)
                },
                zeroOrMore(
                    sequence(
                        zeroOrMore(whitespace()),
                        comma,
                        zeroOrMore(whitespace()),
                        expression(),
                        push {
                            val literal = pop(it) as Expression
                            val array = pop(it) as ArrayLiteral
                            array.withExpression(literal)
                        },
                    ),
                ),
                optional(
                    sequence(
                        zeroOrMore(whitespace()),
                        comma,
                    ),
                ),
            ),
        ),

        zeroOrMore(whitespace()),
        rightSquareBracket,
    )

    open fun declaration() = choice(
        variable(),
        constant(),
        let(),
    )

    open fun variable() = sequence(
        sequence(
            string("var"),
            oneOrMore(sameLineWhitespace()),
            push { Declaration.Variable() },
            lvalueExpressions(),
        ),
    )

    open fun constant() = sequence(
        sequence(
            string("const"),
            oneOrMore(sameLineWhitespace()),
            push { Declaration.Constant() },
            lvalueExpressions(),
        ),
    )

    open fun let() = sequence(
        sequence(
            string("let"),
            oneOrMore(sameLineWhitespace()),
            push { Declaration.Let() },
            lvalueExpressions(),
        ),
    )

    open fun lvalueExpressions(): Rule<Statement> = sequence(
        lvalueExpression(),
        zeroOrMore(
            sequence(
                zeroOrMore(sameLineWhitespace()),
                char(','),
                zeroOrMore(whitespace()),
                lvalueExpression(),
            )
        ),
    )

    open fun lvalueExpression(): Rule<Statement> = choice(
        sequence(
            identifierGrammar.start(),
            zeroOrMore(sameLineWhitespace()),
            char('='),
            zeroOrMore(whitespace()),
            expression(),
            zeroOrMore(sameLineWhitespace()),
            push {
                val expression = pop(it) as Expression
                val lvalue = pop(it) as Identifier
                val declaration = pop(it) as Declaration<*>
                declaration.withDeclarion(lvalue, expression)
            },
        ),
        sequence(
            identifierGrammar.start(),
            zeroOrMore(sameLineWhitespace()),
            push {
                val lvalue = pop(it) as Identifier
                val declaration = pop(it) as Declaration<*>
                declaration.withDeclarion(lvalue, Undefined)
            },
        ),
    )

    open fun ternaryExpression(): Rule<Statement> = sequence(
        zeroOrMore(whitespace()),
        char('?'),
        zeroOrMore(whitespace()),
        expression(),
        zeroOrMore(whitespace()),
        char(':'),
        zeroOrMore(whitespace()),
        expression(),

        push {
            val expression = pop(it) as Expression
            val right = pop(it) as Expression
            val left = pop(it) as Expression
            TernaryExpression(left, right, expression)
        }
    )

    override fun whitespace(): Rule<Statement> = choice(
        super.whitespace(),
        comment(),
    )

    open fun ignorable() = choice(
        semiColon,
        whitespace(),
    )

    open fun comment(): Rule<Statement> = blockComment() or lineComment()

    open fun lineComment(): Rule<Statement> =
        string("//") + zeroOrMore(noneOfChars("\n\r"))

    open fun blockComment(): Rule<Statement> =
        string("/*") + zeroOrMore(testNot(string("*/")) + anyChar()) + string("*/")

    open fun sameLineWhitespace(): Rule<Statement> = sequence(
        testNot(cr()),
        testNot(lf()),
        whitespace(),
    )

    open fun codeSeparator() = choice(
        semiColon,
        lf(),
        cr(),
        crlf(),
    )

    val colon = char(':')
    val semiColon = char(';')
    val period = char('.')
    val comma = char(',')

    val leftParenthesis = char('(')
    val rightParenthesis = char(')')
    val leftSquareBracket = char('[')
    val rightSquareBracket = char(']')
    val leftCurlyBracket = char('{')
    val rightCurlyBracket = char('}')

    val equalChar = char('=')
    val plus = char('+')
    val exclamation = char('!')
    val tilde = char('~')
    val minus = char('-')
    val star = char('*')
    val slash = char('/')
    val percent = char('%')
}