package com.rachk02.pilulier.domaine

import com.rachk02.pilulier.donnees.Medicament
import java.text.Normalizer

/*
 * Garde-fous par famille de médicament (safety.js de l'ancien).
 *
 * Rien ici ne remplace l'ordonnance ni le pharmacien. Ce sont des rappels d'usage courant, faits pour
 * faire poser une question à un professionnel, jamais pour modifier un traitement seul. L'application
 * ne dit jamais « arrête », elle dit « demande ».
 */
data class Famille(
    val id: String,
    val libelle: String,
    val reconnue: List<String>,
    val neJamaisArreter: Boolean = false,
    val conseils: List<String> = emptyList(),
    val surveiller: List<String> = emptyList(),
)

val FAMILLES: List<Famille> = listOf(
    Famille("antiagregant_aspirine", "Antiagrégant plaquettaire (aspirine à faible dose)",
        listOf("acide acetylsalicylique", "acetylsalicylique", "aspirine", "aspegic", "kardegic"), true,
        listOf("Toujours pendant le repas : à jeun, l'aspirine agresse l'estomac.",
            "Ne jamais arrêter de soi-même : l'arrêt expose à un risque de caillot."),
        listOf("saignement", "bleu", "douleur_estomac", "selles_noires")),
    Famille("antiagregant_clopidogrel", "Antiagrégant plaquettaire (clopidogrel)",
        listOf("clopidogrel", "plavix"), true,
        listOf("Ne jamais arrêter sans avis, surtout après une pose de stent.",
            "Prévenir tout dentiste ou chirurgien avant un geste, même bénin."),
        listOf("saignement", "bleu", "selles_noires")),
    Famille("diuretique_anse", "Diurétique de l'anse", listOf("furosemide", "lasilix", "bumetanide", "burinex"), false,
        listOf("Le matin. Après 16 h, la nuit est hachée par les allers-retours aux toilettes.",
            "Se peser régulièrement : une prise de poids rapide signale une rétention d'eau.",
            "Boire selon la consigne du médecin, ni plus ni moins."),
        listOf("crampes", "fatigue", "vertiges", "jambes_gonflees", "soif")),
    Famille("iec", "IEC (inhibiteur de l'enzyme de conversion)",
        listOf("captopril", "enalapril", "ramipril", "lisinopril", "perindopril", "quinapril", "benazepril",
            "fosinopril", "trandolapril", "zestril", "triatec", "coversyl"), true,
        listOf("Se lever doucement, surtout la nuit : la tension chute vite au lever.",
            "Une toux sèche persistante est un effet connu : en parler, elle se corrige.",
            "Éviter les substituts de sel riches en potassium."),
        listOf("toux_seche", "vertiges", "gonflement_visage")),
    Famille("ara2", "Sartan (ARA II)",
        listOf("losartan", "valsartan", "irbesartan", "candesartan", "telmisartan", "olmesartan"), true,
        listOf("Se lever doucement.", "Éviter les substituts de sel riches en potassium."),
        listOf("vertiges", "gonflement_visage")),
    Famille("betabloquant", "Bêta-bloquant",
        listOf("nebivolol", "bisoprolol", "atenolol", "metoprolol", "carvedilol", "propranolol", "sotalol",
            "temerit", "detensiel", "cardensiel"), true,
        listOf("À ne jamais arrêter brutalement : l'arrêt sec peut déclencher une crise cardiaque.",
            "Surveiller le pouls : en dessous de 50 battements par minute, en parler.",
            "Fatigue et extrémités froides sont fréquentes au début."),
        listOf("fatigue", "essoufflement", "palpitations", "vertiges")),
    Famille("sglt2", "Gliflozine (SGLT2)",
        listOf("dapagliflozine", "empagliflozine", "canagliflozine", "forxiga", "jardiance"), false,
        listOf("Boire suffisamment d'eau dans la journée.",
            "Soigner l'hygiène intime : le sucre dans les urines favorise les infections.",
            "En cas de vomissements ou de diarrhée importante, appeler le médecin."),
        listOf("brulures_urinaires", "soif", "urines_frequentes", "fatigue")),
    Famille("metformine", "Metformine", listOf("metformine", "glucophage", "stagid"), false,
        listOf("Pendant ou juste après le repas, sinon nausées et diarrhée.",
            "Arrêt temporaire avant un examen avec produit de contraste : demander au médecin."),
        listOf("nausee", "diarrhee")),
    Famille("sulfamide", "Sulfamide hypoglycémiant",
        listOf("glibenclamide", "gliclazide", "glimepiride", "diamicron", "amarel", "daonil"), false,
        listOf("Ne jamais sauter le repas qui suit la prise : risque d'hypoglycémie.", "Garder du sucre à portée de main."),
        listOf("hypoglycemie", "sueurs", "tremblements")),
    Famille("anticoagulant", "Anticoagulant",
        listOf("warfarine", "coumadine", "previscan", "fluindione", "acenocoumarol", "sintrom", "rivaroxaban",
            "xarelto", "apixaban", "eliquis", "dabigatran", "pradaxa", "heparine"), true,
        listOf("Prendre à heure très régulière : l'écart entre deux prises compte.",
            "Signaler le traitement à tout soignant, dentiste compris.",
            "Sous AVK : garder une alimentation stable en légumes verts."),
        listOf("saignement", "bleu", "selles_noires")),
    Famille("statine", "Statine", listOf("atorvastatine", "simvastatine", "rosuvastatine", "pravastatine", "tahor", "crestor"), false,
        listOf("Plutôt le soir pour la plupart d'entre elles.", "Douleurs musculaires inexpliquées : à signaler, ne pas endurer."),
        listOf("douleurs_musculaires", "fatigue")),
    Famille("levothyroxine", "Hormone thyroïdienne", listOf("levothyroxine", "levothyrox", "l-thyroxine", "euthyrox"), true,
        listOf("À jeun, 30 minutes avant le petit-déjeuner, toujours à la même heure.",
            "Éloigner de 2 h le fer, le calcium et les pansements gastriques."),
        listOf("palpitations", "fatigue")),
    Famille("corticoide", "Corticoïde",
        listOf("prednisone", "prednisolone", "cortancyl", "solupred", "methylprednisolone", "betamethasone"), true,
        listOf("Le matin, pendant le repas.", "Jamais d'arrêt brutal après un traitement prolongé.",
            "Peut faire monter la tension et la glycémie."),
        listOf("insomnie", "soif", "jambes_gonflees")),
    Famille("antibiotique", "Antibiotique",
        listOf("amoxicilline", "augmentin", "azithromycine", "ciprofloxacine", "ceftriaxone", "doxycycline",
            "metronidazole", "flagyl", "clamoxyl", "cotrimoxazole"), false,
        listOf("Aller au bout de la boîte même si ça va mieux : sinon l'infection revient plus résistante.",
            "Respecter l'écart entre les prises."),
        listOf("diarrhee", "nausee")),
    Famille("benzodiazepine", "Somnifère ou anxiolytique",
        listOf("zolpidem", "zopiclone", "bromazepam", "lexomil", "alprazolam", "xanax", "diazepam", "lorazepam",
            "temesta", "oxazepam"), true,
        listOf("Risque de chute la nuit chez la personne âgée : se lever doucement, allumer la lumière.",
            "L'arrêt se fait progressivement, avec le médecin."),
        listOf("vertiges", "fatigue", "confusion")),
    Famille("ipp", "Protecteur d'estomac (IPP)",
        listOf("omeprazole", "esomeprazole", "pantoprazole", "lansoprazole", "inexium", "mopral"), false,
        listOf("30 minutes avant le repas, l'estomac vide."), listOf("diarrhee")),
    Famille("amlodipine", "Inhibiteur calcique",
        listOf("amlodipine", "nifedipine", "lercanidipine", "diltiazem", "verapamil", "amlor"), false,
        listOf("Le gonflement des chevilles en fin de journée est fréquent : à signaler s'il gêne."),
        listOf("jambes_gonflees", "vertiges")),
    Famille("spironolactone", "Diurétique épargneur de potassium", listOf("spironolactone", "aldactone", "eplerenone"), false,
        listOf("Éviter les substituts de sel et les compléments de potassium.", "Contrôles sanguins réguliers du potassium."),
        listOf("crampes", "fatigue")),
    Famille("insuline", "Insuline", listOf("insuline", "lantus", "humalog", "novorapid", "levemir", "tresiba"), true,
        listOf("Ne jamais sauter un repas après une injection rapide.", "Changer de point d'injection à chaque fois.",
            "Garder du sucre à portée de main."),
        listOf("hypoglycemie", "sueurs", "tremblements")),
)

/** Sans accents ni capitales : « Furosémide » et « furosemide » se reconnaissent. */
fun sansAccents(s: String): String =
    Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "")

fun familleDe(med: Medicament): Famille? {
    val texte = sansAccents(med.dci) + " " + sansAccents(med.nom)
    return FAMILLES.firstOrNull { f -> f.reconnue.any { sansAccents(it) in texte } }
}

data class SymptomeConnu(val cle: String, val libelle: String)

val SYMPTOMES: List<SymptomeConnu> = listOf(
    "vertiges" to "Vertiges, tête qui tourne", "toux_seche" to "Toux sèche", "fatigue" to "Grande fatigue",
    "jambes_gonflees" to "Jambes ou chevilles gonflées", "essoufflement" to "Essoufflement",
    "palpitations" to "Palpitations", "saignement" to "Saignement, bleus", "selles_noires" to "Selles noires",
    "crampes" to "Crampes", "soif" to "Soif intense", "urines_frequentes" to "Urines fréquentes",
    "brulures_urinaires" to "Brûlures en urinant", "nausee" to "Nausées", "diarrhee" to "Diarrhée",
    "douleurs_musculaires" to "Douleurs musculaires", "gonflement_visage" to "Gonflement du visage",
    "hypoglycemie" to "Malaise, sueurs, tremblements", "douleur_estomac" to "Douleur d'estomac",
    "insomnie" to "Insomnie", "confusion" to "Confusion", "autre" to "Autre",
).map { (c, l) -> SymptomeConnu(c, l) }

fun libelleSymptome(cle: String): String = SYMPTOMES.firstOrNull { it.cle == cle }?.libelle ?: cle

/** Signes qui justifient d'appeler tout de suite, quel que soit le traitement. */
val DRAPEAUX_ROUGES = setOf("gonflement_visage", "selles_noires", "hypoglycemie")

data class Suspect(val med: Medicament, val famille: Famille)

/** Quels médicaments du carnet peuvent expliquer ce ressenti ? */
fun suspects(cle: String, meds: List<Medicament>): List<Suspect> =
    meds.mapNotNull { m -> familleDe(m)?.takeIf { cle in it.surveiller }?.let { Suspect(m, it) } }

/** Les boutons proposés d'abord : ceux liés au traitement, complétés par quelques ressentis courants. */
fun symptomesSurveilles(meds: List<Medicament>): List<SymptomeConnu> {
    val liste = SYMPTOMES.filter { s -> suspects(s.cle, meds).isNotEmpty() }.toMutableList()
    for (cle in listOf("vertiges", "fatigue", "nausee", "insomnie")) {
        if (liste.size >= 8) break
        if (liste.none { it.cle == cle }) SYMPTOMES.firstOrNull { it.cle == cle }?.let { liste += it }
    }
    return liste.take(8)
}

val CONSIGNES_GENERALES: List<String> = listOf(
    "Une dose oubliée ne se rattrape jamais en doublant la suivante.",
    "Ne pas partager ses médicaments, même avec quelqu'un qui a « la même chose ».",
    "Vérifier la date de péremption à chaque nouvelle boîte.",
    "Garder les boîtes à l'abri de la chaleur et de l'humidité, pas dans la salle de bain.",
    "Emporter la liste des traitements à chaque consultation, y compris aux urgences.",
)
