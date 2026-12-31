package fr.hafdi.portfolio;

import java.util.List;

/**
 * Donnees de demonstration, codees en dur.
 *
 * Ce projet n'a volontairement aucune base de donnees : le sujet est
 * l'identite et les habilitations, pas la gestion de projet.
 *
 * Elles sont partagees par les pages web et par l'API, pour montrer que
 * la MEME ressource peut etre exposee de deux manieres differentes, avec
 * deux mecanismes de securite distincts.
 */
public final class DonneesDemo {

    public record Projet(String code, String nom, String responsable, String etat) {}
    public record Membre(String nom, String fonction, String site) {}

    public static final List<Projet> PROJETS = List.of(
        new Projet("PRJ-104", "Refonte du portail client",    "Claire MARTIN", "en cours"),
        new Projet("PRJ-118", "Migration de l annuaire",      "Mohamed Achraf HAFDI", "en cours"),
        new Projet("PRJ-122", "Socle d authentification",     "Claire MARTIN", "cadrage"),
        new Projet("PRJ-131", "Decommissionnement du legacy", "Thomas LEROY",  "en attente")
    );

    public static final List<Membre> EQUIPE = List.of(
        new Membre("Mohamed Achraf HAFDI", "Chef de projet",                  "Mulhouse"),
        new Membre("Claire MARTIN",        "Responsable pilotage integration","Lyon"),
        new Membre("Thomas LEROY",         "Developpeur",                     "Mulhouse")
    );

    private DonneesDemo() {}
}
