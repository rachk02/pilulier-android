package com.rachk02.pilulier.domaine

/*
 * Le répertoire des médicaments : la base de données publique des médicaments (BDPM), embarquée et
 * consultée sans réseau. Elle est préparée par outils/preparer_bdpm.py, qui en recopie les valeurs telles
 * quelles ; ce fichier-ci n'en fait que des lectures (nom, dosage, forme, quantité par boîte) pour
 * pré-remplir la fiche. Rien n'est enregistré sans l'appui de l'utilisateur.
 *
 * Elle ne connaît que ce qui est autorisé en France, vendu ou dont la vente s'est arrêtée depuis moins
 * de deux ans : une boîte achetée ailleurs, un générique local, n'y sont pas. Elle ne dit rien de la façon de prendre un médicament : les schémas restent ceux du carnet,
 * proposés comme usages courants.
 */

private const val US = '\u001F'
private const val RS = '\u001E'

data class Substance(val nom: String, val dosage: String)

/** Une spécialité, valeurs de la base telles quelles ; le reste en est lu à la demande. */
data class Specialite(
    val cis: String,
    val denomination: String,
    val formeBase: String,
    val voies: String,
    val substances: List<Substance>,
    /** « Commercialisée » ou « Non commercialisée » ; vide dans un fichier d'avant ces colonnes. */
    val etat: String = "",
    /** Statut de l'autorisation : « Autorisation active », « Autorisation abrogée »... */
    val statutAmm: String = "",
    val procedure: String = "",
) {
    /** Vendue en France aujourd'hui, selon la base ; un fichier ancien, sans la colonne, est présumé l'être. */
    val commercialisee: Boolean get() = etat.isEmpty() || (etat == "Commercialisée" && statutAmm == "Autorisation active")
    val homeopathie: Boolean get() = "homéo" in procedure ||
        (substances.isNotEmpty() && substances.all { "HOMÉOPATHIQUE" in it.nom.uppercase() })
    /** Le pays d'un médicament étranger (« CA-02242963 » → « CA ») ; nul pour la base française. */
    val pays: String? get() = cis.substringBefore('-', "").takeIf { it.length == 2 }
    /** L'ordre des suggestions à score égal : ce qui se vend en France d'abord, puis ailleurs, l'homéopathie en dernier. */
    val rang: Int get() = when { homeopathie -> 3; !commercialisee -> 2; pays != null -> 1; else -> 0 }
    /** « DOLIPRANE 500 mg, comprimé » → « Doliprane ». */
    val nom: String get() = nomDe(denomination)
    /** « DOLIPRANE 500 mg, comprimé » → « 500 mg » ; à défaut, le dosage de la substance unique. */
    val dosage: String get() = dosageDe(denomination, formeBase) ?: substances.singleOrNull()?.dosage.orEmpty()
    /** Les substances, en minuscules : « Paracétamol + Phosphate de codéine hémihydraté ». */
    val dci: String get() = substances.joinToString(" + ") { premiereCapitale(it.nom) }
    val forme: Forme? get() = formeDe(formeBase)
}

data class Presentation(val cis: String, val cip13: String, val libelle: String)

class Repertoire(
    val specialites: List<Specialite>,
    presentations: List<Presentation>,
    /** Les dates de mise à jour, à citer avec la source : fichier → JJ/MM/AAAA. */
    val majs: Map<String, String>,
    /**
     * Ce que l'en-tête du fichier de chaque autre pays demande d'afficher avec ses médicaments, par code de pays :
     * « source », « adresse », « licence », « maj », et les mentions d'une licence (« version », « avertissement », « logos »).
     */
    val pays: Map<String, Map<String, String>> = emptyMap(),
) {
    private val parCip = presentations.associateBy { it.cip13 }
    private val parCis = presentations.groupBy { it.cis }
    private val parNumero = specialites.associateBy { it.cis }

    /* Préparé une fois : la recherche tourne à chaque lettre tapée, sur un téléphone modeste. */
    private val noms = specialites.map { normaliser(it.nom) }
    private val mots = specialites.map { s ->
        (normaliser(s.denomination).split(' ') + s.substances.flatMap { normaliser(it.nom).split(' ') })
            .filter { it.isNotEmpty() }.distinct()
    }
    private val rangs = IntArray(specialites.size) { specialites[it].rang }

    fun specialite(cis: String): Specialite? = parNumero[cis]

    /** La date la plus ancienne : celle qu'on peut garantir pour l'ensemble. */
    val miseAJour: String? get() = majs.values.minByOrNull { it.split('/').reversed().joinToString("") }

    fun presentations(s: Specialite): List<Presentation> = parCis[s.cis].orEmpty()

    /**
     * La présentation d'un code-barres. Le Data Matrix d'une boîte française porte « 0 » + le code CIP à
     * 13 chiffres ; un ancien code EAN-13 porte le CIP directement.
     */
    fun parCode(gtin: String?): Pair<Specialite, Presentation>? {
        val g = gtin?.filter { it.isDigit() } ?: return null
        /* GTIN-14 → GTIN-13 ; un UPC-A américain (12 chiffres) est un GTIN-13 commençant par zéro. */
        val cip = when (g.length) { 14 -> g.removePrefix("0"); 12 -> "0$g"; else -> g }
        val p = parCip[cip] ?: return null
        return parNumero[p.cis]?.let { it to p }
    }

    /**
     * Du plus sûr au moins sûr : le nom commence par ce qui est tapé, puis un mot du nom ou d'une
     * substance, puis tous les mots tapés trouvés ; enfin, s'il manque des réponses, une faute de frappe
     * rattrapée sur le premier mot.
     */
    fun chercher(texte: String, limite: Int = 6): List<Specialite> {
        /* « 1g », « 500mg » : les bases écrivent le dosage séparé de son unité (« 1 g », « 500 mg »). */
        val q = normaliser(texte).replace(UNITE_COLLEE, "$1 $2")
        if (q.length < 2) return emptyList()
        val tape = q.split(' ').filter { it.isNotEmpty() }
        val scores = IntArray(specialites.size)
        for (i in specialites.indices) {
            val n = noms[i]
            val m = mots[i]
            scores[i] = when {
                n == q -> 100
                n.startsWith(q) -> 90
                tape.size == 1 && m.any { it.startsWith(q) } -> 70
                tape.size > 1 && tape.all { t -> m.any { it.startsWith(t) } } -> 60
                else -> 0
            }
        }
        if (scores.count { it > 0 } < limite && tape[0].length >= 4) {
            val premier = tape[0]
            val ecart = if (premier.length > 6) 2 else 1
            val reste = tape.drop(1)
            for (i in specialites.indices) if (scores[i] == 0) {
                val debut = noms[i].substringBefore(' ')
                val approche = proche(debut, premier, ecart) ||
                    (debut.length > premier.length && proche(debut.take(premier.length), premier, ecart))
                /* La faute n'est pardonnée qu'au premier mot : les suivants doivent se trouver. */
                if (approche && reste.all { t -> mots[i].any { it.startsWith(t) } }) scores[i] = 40
            }
        }
        return specialites.indices.filter { scores[it] > 0 }
            .sortedWith(compareByDescending<Int> { scores[it] }.thenBy { rangs[it] }.thenBy { specialites[it].denomination.length }
                .thenBy { specialites[it].denomination })
            /* Une même boîte enregistrée plusieurs fois (importations parallèles en Belgique, par exemple)
               n'est proposée qu'une fois. */
            .map { specialites[it] }.distinctBy { it.pays to it.denomination.lowercase() }.take(limite)
    }

    companion object {
        /** Lit le fichier préparé ; une ligne mal formée est ignorée plutôt que de tout refuser. */
        fun lire(lignes: Sequence<String>): Repertoire {
            val specialites = ArrayList<Specialite>(13000)
            val presentations = ArrayList<Presentation>(18000)
            val majs = LinkedHashMap<String, String>()
            val libelles = HashMap<String, String>()
            val pays = LinkedHashMap<String, MutableMap<String, String>>()
            var source = emptyList<String>()
            var code = ""
            for (l in lignes) {
                val c = l.split('\t')
                when (c[0]) {
                    "#maj" -> if (c.size >= 3) majs[c[1]] = c[2]
                    /* Le fichier d'un pays commence par sa source, puis donne son pays : la source lui revient. */
                    "#source" -> source = c
                    "#pays" -> if (c.size >= 2) {
                        code = c[1]
                        pays.getOrPut(code) { LinkedHashMap() }.apply {
                            put("source", source.getOrElse(1) { "" }); put("adresse", source.getOrElse(2) { "" })
                        }
                    }
                    "#licence" -> if (c.size >= 2 && code.isNotEmpty()) pays.getValue(code)["licence"] = c[1]
                    "#majpays" -> if (c.size >= 3) pays.getOrPut(c[1]) { LinkedHashMap() }["maj"] = c[2]
                    "#mention" -> if (c.size >= 3 && code.isNotEmpty()) pays.getValue(code)[c[1]] = c[2]
                    "S" -> if (c.size >= 6) specialites += Specialite(c[1], c[2], c[3], c[4],
                        c[5].split(RS).filter { it.isNotEmpty() }.map {
                            Substance(it.substringBefore(US), it.substringAfter(US, ""))
                        }, c.getOrElse(6) { "" }, c.getOrElse(7) { "" }, c.getOrElse(8) { "" })
                    /* Un fichier étranger répète les mêmes libellés des milliers de fois : une seule copie en mémoire. */
                    "P" -> if (c.size >= 4) presentations += Presentation(c[1], c[2], libelles.getOrPut(c[3]) { c[3] })
                }
            }
            return Repertoire(specialites, presentations, majs, pays)
        }
    }
}

/** Le nom d'un pays, pour l'écran ; un code inconnu reste tel quel. */
fun nomDuPays(code: String): String = when (code) {
    "CA" -> "Canada"
    "US" -> "États-Unis"
    "ES" -> "Espagne"
    "BE" -> "Belgique"
    "CH" -> "Suisse"
    else -> code
}

private val PARENTHESE_SANS_CHIFFRE = Regex("\\s*\\([^()\\d]*\\)")

private val UNITE_COLLEE = Regex("(\\d)(mg|g|ml|mcg|ui|ug)\\b")

private fun premiereCapitale(s: String): String = s.lowercase().replaceFirstChar { it.uppercase() }

/** Le nom commercial : ce qui précède le dosage, en minuscules titrées. */
fun nomDe(denomination: String): String {
    val avant = denomination.substringBefore(',')
    val mots = avant.split(' ').filter { it.isNotEmpty() }
    val fin = mots.indexOfFirst { it.first().isDigit() }.let { if (it <= 0) mots.size else it }
    return mots.take(fin).joinToString(" ") { m ->
        /* « ACCORD », « BIOGARAN » se titrent ; un sigle court (« LP », « AP-HP ») reste tel quel. */
        if (m.length <= 3 && m.all { !it.isLetter() || it.isUpperCase() }) m
        else m.lowercase().split('-').joinToString("-") { it.replaceFirstChar { c -> c.uppercase() } }
    }
}

/**
 * Le dosage écrit dans la dénomination : entre le nom et la virgule, la forme retirée s'il n'y a pas de virgule.
 * Une parenthèse sans chiffre (le parfum : « 500 mg (Grapefruit) ») n'en fait pas partie.
 */
fun dosageDe(denomination: String, forme: String): String? {
    var avant = denomination.substringBefore(',').replace(PARENTHESE_SANS_CHIFFRE, "")
    if (!denomination.contains(',') && forme.isNotBlank()) avant = avant.substringBefore(" $forme")
    val mots = avant.split(' ').filter { it.isNotEmpty() }
    val debut = mots.indexOfFirst { it.first().isDigit() }
    if (debut <= 0) return null
    return mots.drop(debut).joinToString(" ").takeIf { it.isNotBlank() }
}

/** La forme de la fiche d'après la forme pharmaceutique de la base ; nul quand on ne sait pas. */
fun formeDe(texte: String): Forme? {
    val t = normaliser(texte)
    fun a(vararg mots: String) = mots.any { t.contains(it) }
    return when {
        a("sachet", "granules") -> Forme.SACHET
        a("injectable", "perfusion") -> Forme.INJECTION
        a("inhalation") -> Forme.INHALATEUR
        a("transdermique", "patch") -> Forme.PATCH
        a("suppositoire", "ovule") -> Forme.SUPPOSITOIRE
        a("gelule", "capsule") -> Forme.GELULE
        a("comprime", "pastille", "lyophilisat oral") -> Forme.COMPRIME
        a("gouttes", "collyre") -> Forme.GOUTTES
        a("buvable", "sirop") -> Forme.SIROP
        a("creme", "pommade", "gel", "application cutanee") -> Forme.CREME
        else -> null
    }
}

private val UNITES_COMPTEES = "comprime|gelule|capsule|sachet|suppositoire|ovule|ampoule|pastille|dispositif|patch|stylo|seringue|lyophilisat"

/**
 * Combien d'unités de prise contient la boîte, lu dans le libellé de la présentation, ou nul quand le
 * libellé n'est pas sans ambiguïté. « plaquette(s) PVC aluminium de 30 comprimé(s) » → 30 ;
 * « 28 plaquettes unitaires de 1 comprimé » → 28 ; « 1 flacon(s) en verre de 150 ml » → 150 (ml).
 */
fun quantiteDe(libelle: String, forme: Forme?): Double? {
    val t = normaliser(libelle)
    val tete = Regex("^(\\d+) ").find(t)?.groupValues?.get(1)?.toInt()
    return when (forme) {
        Forme.SIROP -> {
            val volumes = Regex("(\\d+(?: \\d+)?) ml\\b").findAll(t).map { it.groupValues[1].replace(" ", ".").toDouble() }.toList()
            volumes.singleOrNull()?.let { it * (tete ?: 1) }
        }
        null, Forme.GOUTTES, Forme.CREME, Forme.INHALATEUR -> null
        else -> {
            val contenu = Regex("de (\\d+) (?:$UNITES_COMPTEES)").findAll(t).map { it.groupValues[1].toInt() }.toList()
            when {
                contenu.size == 1 -> (contenu[0] * (tete ?: 1)).toDouble()
                contenu.isEmpty() && tete != null && Regex("^\\d+ (?:$UNITES_COMPTEES)").containsMatchIn(t) -> tete.toDouble()
                else -> null
            }
        }
    }
}
