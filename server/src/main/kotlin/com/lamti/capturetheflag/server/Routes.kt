package com.lamti.capturetheflag.server

import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.install
import io.ktor.server.auth.Authentication
import io.ktor.server.auth.UserIdPrincipal
import io.ktor.server.auth.authenticate
import io.ktor.server.auth.bearer
import io.ktor.server.auth.principal
import io.ktor.server.plugins.BadRequestException
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.plugins.statuspages.StatusPages
import io.ktor.server.request.path
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.response.respondText
import io.ktor.server.routing.RoutingContext
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.route
import io.ktor.server.routing.routing
import kotlinx.serialization.Serializable
import org.slf4j.LoggerFactory

@Serializable
data class Challenge(val opponentID: String)

@Serializable
data class ActionResult(val accepted: Boolean)

private val logger = LoggerFactory.getLogger("BattleServer")

/** [verifyToken] returns the ID of the player that a Firebase sign-in token belongs to, or null. */
fun Application.battleServer(battles: BattleService, verifyToken: suspend (String) -> String?) {
    install(ContentNegotiation) { json() }
    install(StatusPages) {
        exception<BadRequestException> { call, _ -> call.respond(HttpStatusCode.BadRequest) }
        exception<Throwable> { call, error ->
            logger.error("The action failed", error)
            call.respond(HttpStatusCode.InternalServerError)
        }
    }
    install(Authentication) {
        bearer { authenticate { credential -> verifyToken(credential.token)?.let(::UserIdPrincipal) } }
    }
    routing {
        get("/health") { call.respondText("OK") }
        authenticate {
            route("/games/{gameID}") {
                post("/leave") { act { battles.leave(gameID, player) } }
                post("/battles") {
                    val opponentID = call.receive<Challenge>().opponentID
                    act { battles.challenge(gameID, player, opponentID) }
                }
                route("/battles/{battleID}") {
                    post("/join") { act { battles.join(gameID, battleID, player) } }
                    post("/ready") { act { battles.ready(gameID, battleID, player) } }
                    post("/win") { act { battles.win(gameID, battleID, player) } }
                    post("/acknowledge") { act { battles.acknowledge(gameID, battleID, player) } }
                    post("/tick") { act { battles.tick(gameID, battleID) } }
                }
            }
        }
    }
}

private suspend fun RoutingContext.act(action: suspend ApplicationCall.() -> Boolean) {
    val accepted = call.action()
    logger.info("{} by {}: {}", call.request.path(), call.player.take(6), if (accepted) "accepted" else "rejected")
    call.respond(if (accepted) HttpStatusCode.OK else HttpStatusCode.Conflict, ActionResult(accepted))
}

private val documentID = Regex("[A-Za-z0-9_-]{1,64}")

private fun ApplicationCall.id(name: String): String =
    parameters[name]?.takeIf { documentID.matches(it) } ?: throw BadRequestException("Invalid $name")

private val ApplicationCall.gameID get() = id("gameID")
private val ApplicationCall.battleID get() = id("battleID")
private val ApplicationCall.player get() = checkNotNull(principal<UserIdPrincipal>()).name
