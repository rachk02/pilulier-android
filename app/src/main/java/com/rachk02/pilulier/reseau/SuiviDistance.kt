package com.rachk02.pilulier.reseau

import android.content.Context
import com.rachk02.pilulier.PilulierApplication
import com.rachk02.pilulier.domaine.compteRendu
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put

/*
 * Le suivi à distance : les liaisons de ce téléphone, la publication et la lecture des comptes rendus.
 *
 * Les liaisons sont gardées dans leurs propres préférences, hors de la base : elles ne vont ni dans la
 * sauvegarde ni sur un autre téléphone. Le code de liaison est un secret ; il ne quitte ce téléphone que
 * par l'écran (QR code ou code affiché).
 *
 * Une liaison qui PARTAGE est attachée à un carnet précis : changer de carnet ouvert ne publie pas la santé
 * d'une autre personne au même proche. Une liaison qui SUIT garde le dernier compte rendu reçu, pour qu'il
 * se lise même sans réseau, et l'heure du plus récent : un compte rendu plus ancien est refusé.
 */
object SuiviDistance {
    const val RELAIS = MiseAJour.SITE + "api/suivi"
    private const val PREFS = "suivi-distance"
    private const val LIENS = "liens"

    enum class Role { PARTAGE, SUIT }

    data class Lien(
        val code: String, val relais: String, val role: Role,
        val profilId: Long? = null, val nom: String = "",
        val dernier: Long = 0, val erreur: String? = null,
    ) {
        val id: String get() = Liaison.normaliser(code).take(8)
    }

    private fun prefs(c: Context) = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** Change à chaque modification des liaisons ou à chaque compte rendu reçu : l'écran s'y relit. */
    val changements = kotlinx.coroutines.flow.MutableStateFlow(0)

    fun liens(c: Context): List<Lien> = runCatching {
        Json.parseToJsonElement(prefs(c).getString(LIENS, "[]")!!).jsonArray.map { e ->
            val o = e.jsonObject
            Lien(o["code"]!!.jsonPrimitive.content, o["relais"]!!.jsonPrimitive.content, Role.valueOf(o["role"]!!.jsonPrimitive.content),
                o["profilId"]?.jsonPrimitive?.longOrNull, o["nom"]?.jsonPrimitive?.content.orEmpty(),
                o["dernier"]?.jsonPrimitive?.long ?: 0, o["erreur"]?.jsonPrimitive?.content?.takeIf { it.isNotEmpty() })
        }
    }.getOrDefault(emptyList())

    private fun enregistrer(c: Context, l: List<Lien>) {
        val a: JsonArray = buildJsonArray {
            for (x in l) add(buildJsonObject {
                put("code", x.code); put("relais", x.relais); put("role", x.role.name); put("profilId", x.profilId)
                put("nom", x.nom); put("dernier", x.dernier); put("erreur", x.erreur.orEmpty())
            })
        }
        prefs(c).edit().putString(LIENS, a.toString()).commit()
        changements.value++
    }

    private fun remplacer(c: Context, ancien: Lien, nouveau: Lien?) {
        enregistrer(c, liens(c).mapNotNull { if (it.code == ancien.code && it.role == ancien.role) nouveau else it })
    }

    fun partage(c: Context, profilId: Long) = liens(c).firstOrNull { it.role == Role.PARTAGE && it.profilId == profilId }

    /* -------------------------------------------------------- CÔTÉ PERSONNE SUIVIE */

    /** Crée la liaison d'un carnet et publie aussitôt : le proche qui l'ajoute trouve déjà un compte rendu. */
    suspend fun commencerPartage(c: Context, profilId: Long, nom: String, relais: String = RELAIS): Lien {
        partage(c, profilId)?.let { return it }
        val l = Lien(Liaison.nouveauCode(), relais, Role.PARTAGE, profilId, nom)
        enregistrer(c, liens(c) + l)
        publier(c, l)
        return partage(c, profilId) ?: l
    }

    /** Publie le compte rendu d'une liaison ; rend la raison d'un échec, ou nul. */
    suspend fun publier(c: Context, lien: Lien): String? {
        val app = c.applicationContext as PilulierApplication
        val raison = try {
            val corps = withContext(Dispatchers.Default) {
                val carnets = app.depot.carnets()
                val profil = carnets.profils.firstOrNull { it.id == lien.profilId } ?: return@withContext null
                val (mesures, symptomes) = app.depot.pourLeSuivi()
                val seuils = app.depot.reglagesActuels().seuils[profil.id].orEmpty()
                val clair = compteRendu(profil, carnets, mesures, symptomes, seuils, { c.getString(it.unite) }).toString()
                Liaison.sceller(clair, Liaison.cles(lien.code))
            } ?: return "Le carnet partagé n’existe plus sur ce téléphone."
            val r = Reseau.appeler("${lien.relais}?id=${cles(lien).id}", "PUT", corps)
            when (r.code) {
                200 -> null
                404 -> "Le relais n’est pas en service à cette adresse."
                else -> "Le relais a répondu ${r.code}."
            }
        } catch (e: Exception) {
            "Pas de réseau pour l’instant : le compte rendu partira au prochain essai."
        }
        liens(c).firstOrNull { it.code == lien.code && it.role == lien.role }?.let {
            remplacer(c, it, it.copy(dernier = if (raison == null) System.currentTimeMillis() else it.dernier, erreur = raison))
        }
        return raison
    }

    /** Après chaque prise notée, à chaque rappel, à l'ouverture : tout ce que ce téléphone partage. */
    suspend fun publierTout(c: Context) {
        for (l in liens(c)) if (l.role == Role.PARTAGE) publier(c, l)
    }

    /* ----------------------------------------------------------------- CÔTÉ PROCHE */

    data class Recu(val rapport: JsonObject, val lien: Lien)

    /** Ajoute une liaison à suivre et lit son premier compte rendu. Rend l'erreur, ou nul. */
    suspend fun suivre(c: Context, code: String, relais: String = RELAIS): String? {
        if (!Liaison.valide(code)) return "Ce code n’a pas la bonne longueur : 20 lettres et chiffres."
        val normal = Liaison.normaliser(code)
        if (liens(c).any { it.role == Role.SUIT && it.code == normal }) return "Ce proche est déjà suivi sur ce téléphone."
        if (liens(c).any { it.role == Role.PARTAGE && it.code == normal }) return "Ce code est celui que ce téléphone partage."
        val l = Lien(normal, relais, Role.SUIT)
        enregistrer(c, liens(c) + l)
        return recevoir(c, l).exceptionOrNull()?.message
    }

    /** Le compte rendu le plus récent du relais ; à défaut, le dernier gardé sur ce téléphone. */
    suspend fun recevoir(c: Context, lien: Lien): Result<Recu?> {
        val r = try { Reseau.appeler("${lien.relais}?id=${cles(lien).id}") } catch (e: Exception) {
            return Result.failure(Exception("Pas de réseau : le dernier compte rendu reçu est affiché."))
        }
        if (r.code == 404) return Result.success(null.also { noter(c, lien, "Rien n’a encore été publié pour ce code.") })
        if (r.code != 200) return Result.failure(Exception("Le relais a répondu ${r.code}."))
        val rapport = try {
            Json.parseToJsonElement(withContext(Dispatchers.Default) { Liaison.ouvrir(r.corps, cles(lien)) }).jsonObject
        } catch (e: Exception) {
            noter(c, lien, e.message); return Result.failure(e)
        }
        val at = rapport["at"]?.jsonPrimitive?.longOrNull ?: 0
        if (at < lien.dernier) {
            val e = Exception("Le relais a rendu un compte rendu plus ancien que le dernier lu : il est ignoré.")
            noter(c, lien, e.message); return Result.failure(e)
        }
        val nom = rapport["profil"]?.jsonObject?.get("nom")?.jsonPrimitive?.content.orEmpty()
        val maj = lien.copy(nom = nom.ifEmpty { lien.nom }, dernier = at, erreur = null)
        liens(c).firstOrNull { it.code == lien.code && it.role == lien.role }?.let { remplacer(c, it, maj) }
        prefs(c).edit().putString("recu-" + lien.code, rapport.toString()).commit()
        return Result.success(Recu(rapport, maj))
    }

    fun dernierRecu(c: Context, lien: Lien): JsonObject? =
        prefs(c).getString("recu-" + lien.code, null)?.let { runCatching { Json.parseToJsonElement(it).jsonObject }.getOrNull() }

    private fun noter(c: Context, lien: Lien, erreur: String?) {
        liens(c).firstOrNull { it.code == lien.code && it.role == lien.role }?.let { remplacer(c, it, it.copy(erreur = erreur)) }
    }

    /* ------------------------------------------------------------------- COMMUN */

    /** Rompre : la liaison disparaît d'ici ; si ce téléphone partageait, le bloc est effacé du relais. */
    suspend fun rompre(c: Context, lien: Lien) {
        if (lien.role == Role.PARTAGE) runCatching { Reseau.appeler("${lien.relais}?id=${cles(lien).id}", "DELETE") }
        prefs(c).edit().remove("recu-" + lien.code).commit()
        remplacer(c, lien, null)
    }

    /**
     * Quand un carnet disparaît (profil supprimé, tout effacé, sauvegarde restaurée), ses liaisons partent
     * avec lui, et leur compte rendu est effacé du relais. Sans cela, une liaison restée attachée à un
     * numéro de profil enverrait au même proche la santé d'une autre personne, celle qui prendrait ce
     * numéro après une restauration. [profilId] nul : toutes les liaisons, y compris celles qui suivent.
     */
    suspend fun oublier(c: Context, profilId: Long?) {
        for (l in liens(c)) if (profilId == null || (l.role == Role.PARTAGE && l.profilId == profilId)) rompre(c, l)
    }

    /** Ce que le relais dit de lui-même : « durable », « memoire », ou nul s'il ne répond pas comme un relais Pilulier. */
    suspend fun stockage(relais: String = RELAIS): String? = runCatching {
        val r = Reseau.appeler("$relais?id=sonde")
        val o = Json.parseToJsonElement(r.corps).jsonObject
        if (r.code == 400 && o["service"]?.jsonPrimitive?.content == "pilulier-suivi") o["stockage"]?.jsonPrimitive?.content else null
    }.getOrNull()

    /* L'étirement coûte : les clés d'une liaison sont gardées en mémoire le temps que l'application vit. */
    private val memoireCles = java.util.concurrent.ConcurrentHashMap<String, Liaison.Cles>()
    private suspend fun cles(l: Lien) = memoireCles[l.code] ?: withContext(Dispatchers.Default) { Liaison.cles(l.code) }.also { memoireCles[l.code] = it }
}
