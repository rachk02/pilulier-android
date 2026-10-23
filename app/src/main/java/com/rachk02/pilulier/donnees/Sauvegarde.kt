package com.rachk02.pilulier.donnees

import com.rachk02.pilulier.domaine.Forme
import com.rachk02.pilulier.domaine.Horaire
import com.rachk02.pilulier.domaine.Repas
import com.rachk02.pilulier.domaine.StatutEnregistre
import com.rachk02.pilulier.domaine.TypeMesure
import com.rachk02.pilulier.domaine.TypePlan
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import java.time.Instant
import java.time.LocalTime
import java.util.Base64

/*
 * La sauvegarde du carnet, en JSON lisible : les données ne sont pas prisonnières de l'application.
 *
 * Deux formats sont lus. Le format 2 est celui-ci. Le format 1 est celui de l'ancien Pilulier (PWA) :
 * c'est par lui qu'un carnet tenu dans l'ancienne application passe dans la nouvelle. Une restauration
 * est d'abord lue en entier ; rien n'est effacé tant que le fichier n'a pas été compris.
 */
data class Contenu(
    val profils: List<Profil> = emptyList(),
    val medicaments: List<Medicament> = emptyList(),
    val plans: List<Plan> = emptyList(),
    val prises: List<Prise> = emptyList(),
    val mouvements: List<MouvementStock> = emptyList(),
    val reglages: List<Reglage> = emptyList(),
    val mesures: List<Mesure> = emptyList(),
    val symptomes: List<Symptome> = emptyList(),
    /** Les photos de boîtes, par nom de fichier : une sauvegarde restaurée doit les rendre aussi. */
    val photos: Map<String, ByteArray> = emptyMap(),
    val transmissions: List<Transmission> = emptyList(),
) {
    /** Retire ce qui pointe vers une ligne absente : la base refuserait une clé étrangère orpheline. */
    fun coherent(): Contenu {
        val p = profils.map { it.id }.toSet()
        val meds = medicaments.filter { it.profilId in p }
        val m = meds.map { it.id }.toSet()
        return copy(
            medicaments = meds,
            plans = plans.filter { it.medId in m },
            prises = prises.filter { it.medId in m }.distinctBy { it.medId to it.creneau },
            mouvements = mouvements.filter { it.medId in m },
            mesures = mesures.filter { it.profilId in p },
            symptomes = symptomes.filter { it.profilId in p },
            transmissions = transmissions.filter { it.profilId in p },
            photos = photos.filterKeys { n ->
                Photos.nomValide(n) && (meds.any { it.photo == n || it.photoDos == n } ||
                    profils.any { it.avatarType == "photo" && it.avatarValeur == n })
            },
        )
    }
}

class SauvegardeIllisible(message: String) : Exception(message)

object Sauvegarde {
    private val json = Json { prettyPrint = true }

    /* ------------------------------------------------------------ ÉCRIRE */

    fun exporter(c: Contenu, maintenant: Instant = Instant.now()): String = json.encodeToString(
        JsonObject.serializer(),
        buildJsonObject {
            put("app", "pilulier")
            put("format", 2)
            put("exporteeLe", maintenant.toString())
            put("tables", buildJsonObject {
                put("profils", liste(c.profils) { p ->
                    put("id", p.id); put("nom", p.nom); put("relation", p.relation); put("notes", p.notes)
                    put("medecinNom", p.medecinNom); put("medecinTelephone", p.medecinTelephone)
                    put("pharmacieNom", p.pharmacieNom); put("pharmacieTelephone", p.pharmacieTelephone)
                    put("archive", p.archive); put("creeLe", p.creeLe)
                    put("naissance", p.naissance?.toString()); put("sexe", p.sexe); put("groupeSanguin", p.groupeSanguin)
                    put("poidsKg", p.poidsKg); put("allergies", p.allergies); put("aucuneAllergie", p.aucuneAllergie)
                    put("pathologies", p.pathologies); put("urgenceNom", p.urgenceNom)
                    put("urgenceTelephone", p.urgenceTelephone)
                    put("avatarType", p.avatarType); put("avatarValeur", p.avatarValeur)
                })
                put("medicaments", liste(c.medicaments) { m ->
                    put("id", m.id); put("profilId", m.profilId); put("nom", m.nom); put("dci", m.dci)
                    put("forme", m.forme.name); put("dosage", m.dosage); put("couleur", m.couleur)
                    put("consignes", m.consignes); put("repas", m.repas.name); put("notes", m.notes)
                    put("prescripteur", m.prescripteur); put("refOrdonnance", m.refOrdonnance)
                    put("debut", m.debut?.toString()); put("fin", m.fin?.toString())
                    put("stock", m.stock); put("seuilAlerte", m.seuilAlerte); put("qteBoite", m.qteBoite)
                    put("prixBoite", m.prixBoite); put("archive", m.archive); put("creeLe", m.creeLe)
                    put("peremption", m.peremption?.toString()); put("lot", m.lot); put("gtin", m.gtin)
                    put("photo", m.photo); put("photoDos", m.photoDos)
                })
                put("plans", liste(c.plans) { p ->
                    put("id", p.id); put("medId", p.medId); put("profilId", p.profilId); put("type", p.type.name)
                    put("horaires", Convertisseurs.horairesVersTexte(p.horaires))
                    put("joursSemaine", Convertisseurs.joursVersTexte(p.joursSemaine))
                    put("intervalleJours", p.intervalleJours); put("cycleOn", p.cycleOn); put("cycleOff", p.cycleOff)
                    put("ancre", p.ancre?.toString()); put("actif", p.actif)
                })
                put("prises", liste(c.prises) { p ->
                    put("id", p.id); put("profilId", p.profilId); put("medId", p.medId); put("planId", p.planId)
                    put("creneau", p.creneau); put("prevuA", p.prevuA); put("statut", p.statut.name)
                    put("priseA", p.priseA); put("dose", p.dose); put("note", p.note); put("majLe", p.majLe)
                })
                put("mouvements", liste(c.mouvements) { m ->
                    put("id", m.id); put("medId", m.medId); put("profilId", m.profilId); put("delta", m.delta)
                    put("raison", m.raison); put("note", m.note); put("creeLe", m.creeLe)
                })
                put("reglages", liste(c.reglages) { r -> put("cle", r.cle); put("valeur", r.valeur) })
                put("mesures", liste(c.mesures) { m ->
                    put("id", m.id); put("profilId", m.profilId); put("type", m.type.name)
                    put("v1", m.v1); put("v2", m.v2); put("v3", m.v3); put("note", m.note); put("le", m.le)
                })
                put("symptomes", liste(c.symptomes) { s ->
                    put("id", s.id); put("profilId", s.profilId); put("cle", s.cle)
                    put("intensite", s.intensite); put("note", s.note); put("le", s.le)
                })
                put("transmissions", liste(c.transmissions) { x ->
                    put("id", x.id); put("profilId", x.profilId); put("texte", x.texte)
                    put("auteur", x.auteur); put("important", x.important); put("le", x.le)
                })
            })
            put("photos", buildJsonObject { c.photos.forEach { (n, o) -> put(n, Base64.getEncoder().encodeToString(o)) } })
        },
    )

    private fun <T> liste(l: List<T>, ligne: kotlinx.serialization.json.JsonObjectBuilder.(T) -> Unit) =
        buildJsonArray { l.forEach { add(buildJsonObject { ligne(it) }) } }

    /* ------------------------------------------------------------- LIRE */

    fun importer(texte: String): Contenu {
        val racine = try { json.parseToJsonElement(texte).jsonObject } catch (e: Exception) {
            throw SauvegardeIllisible("Ce fichier n’est pas une sauvegarde lisible.")
        }
        if (racine.texte("app") != "pilulier") throw SauvegardeIllisible("Ce fichier n’est pas une sauvegarde de Pilulier.")
        return try {
            when (racine.nombre("format")?.toInt()) {
                2 -> lireFormat2(racine.objet("tables")).copy(photos = photosDe(racine.objet("photos")))
                1, null -> lireAncien(racine.objet("data"))
                Chiffrement.FORMAT -> throw SauvegardeIllisible("Cette sauvegarde est chiffrée : il faut son mot de passe.")
                else -> throw SauvegardeIllisible("Cette sauvegarde vient d’une version plus récente de Pilulier.")
            }.coherent()
        } catch (e: SauvegardeIllisible) {
            throw e
        } catch (e: Exception) {
            throw SauvegardeIllisible("La sauvegarde est incomplète ou abîmée.")
        }
    }

    private fun lireFormat2(t: JsonObject) = Contenu(
        profils = t.lignes("profils").map { o ->
            Profil(o.long("id"), o.texte("nom") ?: "", o.texte("relation") ?: "", o.texte("notes") ?: "",
                o.texte("medecinNom") ?: "", o.texte("medecinTelephone") ?: "",
                o.texte("pharmacieNom") ?: "", o.texte("pharmacieTelephone") ?: "",
                o.bool("archive"), o.nombre("creeLe")?.toLong() ?: 0,
                /* Absents des sauvegardes d'avant la v3 : les valeurs par défaut s'appliquent. */
                Convertisseurs.texteVersDate(o.texte("naissance")), o.texte("sexe") ?: "", o.texte("groupeSanguin") ?: "",
                o.nombre("poidsKg"), o.texte("allergies") ?: "", o.bool("aucuneAllergie"), o.texte("pathologies") ?: "",
                o.texte("urgenceNom") ?: "", o.texte("urgenceTelephone") ?: "",
                o.texte("avatarType") ?: "", o.texte("avatarValeur") ?: "")
        },
        medicaments = t.lignes("medicaments").map { o ->
            Medicament(o.long("id"), o.long("profilId"), o.texte("nom") ?: "", o.texte("dci") ?: "",
                Convertisseurs.texteVersForme(o.texte("forme") ?: ""), o.texte("dosage") ?: "",
                o.nombre("couleur")?.toLong() ?: COULEURS_MEDICAMENT.first(), o.texte("consignes") ?: "",
                Convertisseurs.texteVersRepas(o.texte("repas") ?: ""), o.texte("notes") ?: "",
                o.texte("prescripteur") ?: "", o.texte("refOrdonnance") ?: "",
                Convertisseurs.texteVersDate(o.texte("debut")), Convertisseurs.texteVersDate(o.texte("fin")),
                o.nombre("stock"), o.nombre("seuilAlerte"), o.nombre("qteBoite"), o.nombre("prixBoite"),
                o.bool("archive"), o.nombre("creeLe")?.toLong() ?: 0,
                /* Absents des sauvegardes d'avant la v4. */
                peremption = Convertisseurs.texteVersDate(o.texte("peremption")), lot = o.texte("lot") ?: "",
                gtin = o.texte("gtin") ?: "", photo = o.texte("photo") ?: "", photoDos = o.texte("photoDos") ?: "")
        },
        plans = t.lignes("plans").map { o ->
            Plan(o.long("id"), o.long("medId"), o.long("profilId"), Convertisseurs.texteVersType(o.texte("type") ?: ""),
                Convertisseurs.texteVersHoraires(o.texte("horaires") ?: ""),
                Convertisseurs.texteVersJours(o.texte("joursSemaine") ?: ""),
                o.nombre("intervalleJours")?.toInt() ?: 1, o.nombre("cycleOn")?.toInt() ?: 0,
                o.nombre("cycleOff")?.toInt() ?: 0, Convertisseurs.texteVersDate(o.texte("ancre")), o.bool("actif", true))
        },
        prises = t.lignes("prises").map { o ->
            Prise(o.long("id"), o.long("profilId"), o.long("medId"), o.long("planId"), o.texte("creneau") ?: "",
                o.long("prevuA"), StatutEnregistre.valueOf(o.texte("statut") ?: ""), o.nombre("priseA")?.toLong(),
                o.nombre("dose") ?: 1.0, o.texte("note") ?: "", o.nombre("majLe")?.toLong() ?: 0)
        },
        mouvements = t.lignes("mouvements").map { o ->
            MouvementStock(o.long("id"), o.long("medId"), o.long("profilId"), o.nombre("delta") ?: 0.0,
                o.texte("raison") ?: "", o.texte("note") ?: "", o.nombre("creeLe")?.toLong() ?: 0)
        },
        reglages = t.lignes("reglages").map { o -> Reglage(o.texte("cle") ?: "", o.texte("valeur") ?: "") },
        mesures = t.lignes("mesures").map { o ->
            Mesure(o.long("id"), o.long("profilId"), Convertisseurs.texteVersMesure(o.texte("type") ?: ""),
                o.nombre("v1") ?: 0.0, o.nombre("v2"), o.nombre("v3"), o.texte("note") ?: "", o.long("le"))
        },
        symptomes = t.lignes("symptomes").map { o ->
            Symptome(o.long("id"), o.long("profilId"), o.texte("cle") ?: "", o.nombre("intensite")?.toInt() ?: 2,
                o.texte("note") ?: "", o.long("le"))
        },
        transmissions = t.lignes("transmissions").map { o ->
            Transmission(o.long("id"), o.long("profilId"), o.texte("texte") ?: "", o.texte("auteur") ?: "",
                o.texte("important") == "true", o.long("le"))
        },
    )

    /* ------------------------------------------------- L'ANCIEN PILULIER */

    private val FORMES_ANCIENNES = mapOf(
        "comprime" to Forme.COMPRIME, "gelule" to Forme.GELULE, "sirop" to Forme.SIROP, "gouttes" to Forme.GOUTTES,
        "injection" to Forme.INJECTION, "inhalateur" to Forme.INHALATEUR, "patch" to Forme.PATCH,
        "sachet" to Forme.SACHET, "suppositoire" to Forme.SUPPOSITOIRE, "creme" to Forme.CREME,
    )
    private val REPAS_ANCIENS = mapOf(
        "any" to Repas.PEU_IMPORTE, "before" to Repas.AVANT, "during" to Repas.PENDANT,
        "after" to Repas.APRES, "empty" to Repas.A_JEUN,
    )
    private val PLANS_ANCIENS = mapOf(
        "daily" to TypePlan.QUOTIDIEN, "weekdays" to TypePlan.CERTAINS_JOURS, "interval" to TypePlan.INTERVALLE,
        "cycle" to TypePlan.CYCLE, "prn" to TypePlan.SI_BESOIN,
    )
    private val MESURES_ANCIENNES = mapOf(
        "bp" to TypeMesure.TENSION, "glucose" to TypeMesure.GLYCEMIE, "weight" to TypeMesure.POIDS,
        "temp" to TypeMesure.TEMPERATURE,
    )

    private fun JsonObject.anciennes(table: String): List<JsonObject> =
        (this[table] as? JsonObject)?.get("rows")?.let { r -> (r as? JsonArray)?.map { it.jsonObject } }.orEmpty()

    /** Les champs JSON de l'ancien sont parfois une chaîne qui contient du JSON, parfois déjà décodés. */
    private fun JsonObject.jsonInterne(cle: String): JsonElement? = when (val v = this[cle]) {
        is JsonPrimitive -> if (v.isString) runCatching { json.parseToJsonElement(v.content) }.getOrNull() else null
        null, JsonNull -> null
        else -> v
    }

    private fun couleurHex(s: String?): Long =
        s?.removePrefix("#")?.takeIf { it.length == 6 }?.toLongOrNull(16)?.let { 0xFF000000 or it } ?: COULEURS_MEDICAMENT.first()

    private fun lireAncien(d: JsonObject): Contenu {
        val photos = mutableMapOf<String, ByteArray>()
        /* L'ancien gardait la photo dans la ligne, en data-URL : on la décode en fichier. */
        fun photoAncienne(o: JsonObject, cle: String, nom: String): String {
            val octets = o.texte(cle)?.substringAfter("base64,", "")?.takeIf { it.isNotEmpty() }
                ?.let { runCatching { Base64.getDecoder().decode(it) }.getOrNull() } ?: return ""
            photos[nom] = octets
            return nom
        }
        val profils = d.anciennes("profiles").map { o ->
            Profil(o.long("id"), o.texte("name") ?: "", o.texte("relation") ?: "", o.texte("notes") ?: "",
                o.texte("doctor_name") ?: "", o.texte("doctor_phone") ?: "",
                o.texte("pharmacy_name") ?: "", o.texte("pharmacy_phone") ?: "",
                o.bool("archived"), o.nombre("created_at")?.toLong() ?: 0,
                Convertisseurs.texteVersDate(o.texte("birthdate")),
                o.texte("sex")?.takeIf { it == "M" || it == "F" } ?: "", o.texte("blood_type") ?: "",
                o.nombre("weight_kg"), o.texte("allergies") ?: "", false, o.texte("conditions") ?: "",
                o.texte("emergency_name") ?: "", o.texte("emergency_phone") ?: "",
                /* Le portrait : la même graine redonne le même visage ; une photo devient un fichier. */
                o.texte("avatar_kind").takeIf { it == "doodle" || it == "initials" || it == "photo" } ?: "",
                if (o.texte("avatar_kind") == "photo") photoAncienne(o, "avatar_value", "ancien-profil-${o.long("id")}.jpg")
                else o.texte("avatar_value") ?: "")
        }
        val meds = d.anciennes("meds").map { o ->
            Medicament(o.long("id"), o.long("profile_id"), o.texte("name") ?: "", o.texte("dci") ?: "",
                FORMES_ANCIENNES[o.texte("form")] ?: Forme.COMPRIME, o.texte("strength") ?: "",
                couleurHex(o.texte("color")), o.texte("instructions") ?: "",
                REPAS_ANCIENS[o.texte("food_rule")] ?: Repas.PEU_IMPORTE, o.texte("notes") ?: "",
                o.texte("prescriber") ?: "", o.texte("prescription_ref") ?: "",
                Convertisseurs.texteVersDate(o.texte("start_date")), Convertisseurs.texteVersDate(o.texte("end_date")),
                o.nombre("stock_qty"), o.nombre("stock_alert"), o.nombre("pack_qty"), o.nombre("pack_price"),
                o.bool("archived"), o.nombre("created_at")?.toLong() ?: 0,
                peremption = Convertisseurs.texteVersDate(o.texte("expiry")), lot = o.texte("lot") ?: "",
                gtin = o.texte("gtin") ?: "",
                photo = photoAncienne(o, "photo", "ancien-${o.long("id")}.jpg"),
                photoDos = photoAncienne(o, "photo_back", "ancien-${o.long("id")}-dos.jpg"))
        }
        val plans = d.anciennes("schedules").map { o ->
            val horaires = (o.jsonInterne("times") as? JsonArray).orEmpty().mapNotNull { h ->
                val x = h.jsonObject
                val t = x.texte("t") ?: return@mapNotNull null
                Horaire(LocalTime.parse(t), doseLue(x.nombre("dose")?.toString()))
            }
            val jours = (o.jsonInterne("weekdays") as? JsonArray).orEmpty()
                .mapNotNull { (it as? JsonPrimitive)?.longOrNull?.toInt() }.toSet()
            Plan(o.long("id"), o.long("med_id"), o.long("profile_id"), PLANS_ANCIENS[o.texte("kind")] ?: TypePlan.QUOTIDIEN,
                horaires, jours, o.nombre("interval_days")?.toInt() ?: 1, o.nombre("cycle_on")?.toInt() ?: 0,
                o.nombre("cycle_off")?.toInt() ?: 0, Convertisseurs.texteVersDate(o.texte("anchor_date")),
                o.bool("active", true))
        }
        val prises = d.anciennes("intakes").mapNotNull { o ->
            val statut = when (o.texte("status")) {
                "taken" -> StatutEnregistre.PRIS
                "skipped" -> StatutEnregistre.SAUTE
                else -> return@mapNotNull null
            }
            Prise(o.long("id"), o.long("profile_id"), o.long("med_id"), o.long("schedule_id"), o.texte("slot") ?: "",
                o.long("planned_at"), statut, o.nombre("taken_at")?.toLong(), o.nombre("dose") ?: 1.0,
                o.texte("note") ?: "", o.nombre("updated_at")?.toLong() ?: 0)
        }
        val mouvements = d.anciennes("stock_moves").map { o ->
            MouvementStock(o.long("id"), o.long("med_id"), o.long("profile_id"), o.nombre("delta") ?: 0.0,
                o.texte("reason") ?: "", o.texte("note") ?: "", o.nombre("created_at")?.toLong() ?: 0)
        }
        val mesures = d.anciennes("measures").mapNotNull { o ->
            val type = MESURES_ANCIENNES[o.texte("kind")] ?: return@mapNotNull null
            Mesure(o.long("id"), o.long("profile_id"), type, o.nombre("v1") ?: return@mapNotNull null,
                o.nombre("v2"), o.nombre("v3"), o.texte("note") ?: "", o.long("at"))
        }
        val symptomes = d.anciennes("symptoms").map { o ->
            Symptome(o.long("id"), o.long("profile_id"), o.texte("key") ?: "autre",
                o.nombre("severity")?.toInt() ?: 1, o.texte("note") ?: "", o.long("at"))
        }
        return Contenu(profils, meds, plans, prises, mouvements, reglagesAnciens(d), mesures, symptomes, photos)
    }

    /* Les réglages qui ont un équivalent ici ; les autres (sonnerie, voix, relais) n'existent pas encore. */
    private fun reglagesAnciens(d: JsonObject): List<Reglage> {
        val v = d.anciennes("settings").associate { o ->
            (o.texte("id") ?: "") to (o.texte("value")?.let { runCatching { json.parseToJsonElement(it) }.getOrNull() })
        }
        fun p(cle: String) = v[cle] as? JsonPrimitive
        val out = mutableListOf<Reglage>()
        p("active_profile")?.longOrNull?.let { out += Reglage(Reglages.PROFIL_ACTIF, it.toString()) }
        p("alarm_window_min")?.longOrNull?.let { out += Reglage(Reglages.FENETRE, it.toString()) }
        p("auto_stock")?.booleanOrNull?.let { out += Reglage(Reglages.STOCK_AUTO, it.toString()) }
        p("caregiver_name")?.content?.let { out += Reglage(Reglages.PROCHE_NOM, it) }
        p("caregiver_phone")?.content?.let { out += Reglage(Reglages.PROCHE_TEL, it) }
        p("currency")?.content?.let { out += Reglage(Reglages.DEVISE, it) }
        p("voice")?.booleanOrNull?.let { out += Reglage(Reglages.VOIX, it.toString()) }
        p("voice_rate")?.doubleOrNull?.let { out += Reglage(Reglages.DEBIT_VOIX, it.toString()) }
        p("simple_mode")?.booleanOrNull?.let { out += Reglage(Reglages.MODE_SIMPLE, it.toString()) }
        p("simple_lock")?.booleanOrNull?.let { out += Reglage(Reglages.SORTIE_PROTEGEE, it.toString()) }
        when (p("theme")?.content) {
            "light" -> out += Reglage(Reglages.THEME, ChoixTheme.CLAIR.name)
            "dark" -> out += Reglage(Reglages.THEME, ChoixTheme.SOMBRE.name)
        }
        when (p("scale")?.content) {
            "normal" -> out += Reglage(Reglages.TAILLE, TailleTexte.NORMALE.name)
            "xlarge" -> out += Reglage(Reglages.TAILLE, TailleTexte.TRES_GRANDE.name)
        }
        if (p("contrast")?.content == "high") out += Reglage(Reglages.CONTRASTE, "true")
        /* Un carnet restauré a déjà été ouvert : pas de visite d'accueil par-dessus. */
        out += Reglage(Reglages.ACCUEILLI, "true")
        return out
    }

    /* --------------------------------------------------------- OUTILS */

    private fun photosDe(o: JsonObject): Map<String, ByteArray> = o.mapNotNull { (n, v) ->
        val b64 = (v as? JsonPrimitive)?.takeIf { it.isString }?.content ?: return@mapNotNull null
        runCatching { n to Base64.getDecoder().decode(b64) }.getOrNull()
    }.toMap()

    private fun JsonObject.objet(cle: String) = this[cle]?.jsonObject ?: JsonObject(emptyMap())
    private fun JsonObject.lignes(cle: String) = this[cle]?.jsonArray?.map { it.jsonObject }.orEmpty()
    private fun JsonObject.texte(cle: String): String? = (this[cle] as? JsonPrimitive)?.takeIf { it !is JsonNull }?.content
    private fun JsonObject.nombre(cle: String): Double? = (this[cle] as? JsonPrimitive)?.doubleOrNull
    private fun JsonObject.long(cle: String): Long = nombre(cle)?.toLong() ?: 0
    private fun JsonObject.bool(cle: String, defaut: Boolean = false): Boolean {
        val p = this[cle] as? JsonPrimitive ?: return defaut
        return p.booleanOrNull ?: p.doubleOrNull?.let { it != 0.0 } ?: defaut
    }
}
