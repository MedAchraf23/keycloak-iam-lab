package fr.hafdi.portfolio;

import java.util.List;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Les pages de l'application.
 *
 * Les annotations @PreAuthorize posent le second niveau de controle.
 * Elles ne fonctionnent que parce que SecurityConfig porte @EnableMethodSecurity.
 *
 * hasAnyRole("chef-de-projet") cherche l'autorite "ROLE_chef-de-projet" :
 * Spring ajoute le prefixe ROLE_ tout seul. C'est pour cela que la traduction
 * le pose a la source.
 */
@Controller
public class PageController {

    /** Donnees de demonstration. Aucune base de donnees dans ce projet. */
    public record Projet(String code, String nom, String responsable, String etat) {}
    public record Membre(String nom, String fonction, String site) {}

    private static final List<Projet> PROJETS = List.of(
        new Projet("PRJ-104", "Refonte du portail client",   "Claire MARTIN", "en cours"),
        new Projet("PRJ-118", "Migration de l annuaire",     "Mohamed Achraf HAFDI", "en cours"),
        new Projet("PRJ-122", "Socle d authentification",    "Claire MARTIN", "cadrage"),
        new Projet("PRJ-131", "Decommissionnement du legacy","Thomas LEROY",  "en attente")
    );

    private static final List<Membre> EQUIPE = List.of(
        new Membre("Mohamed Achraf HAFDI", "Chef de projet",                 "Mulhouse"),
        new Membre("Claire MARTIN",        "Responsable pilotage integration","Lyon"),
        new Membre("Thomas LEROY",         "Developpeur",                    "Mulhouse")
    );

    // =====================================================================
    //  Pages ouvertes
    // =====================================================================

    @GetMapping("/")
    public String pagePublique() {
        return "index";
    }

    // =====================================================================
    //  Pages reservees aux membres du groupe (porte d'entree)
    // =====================================================================

    @GetMapping("/accueil")
    public String pageAccueil(@AuthenticationPrincipal OidcUser utilisateur,
                              Authentication authentification,
                              Model modele) {

        modele.addAttribute("nom",      utilisateur.getFullName());
        modele.addAttribute("username", utilisateur.getPreferredUsername());
        modele.addAttribute("email",    utilisateur.getEmail());
        modele.addAttribute("sub",      utilisateur.getSubject());
        modele.addAttribute("declarations", utilisateur.getClaims());
        modele.addAttribute("autorites", authentification.getAuthorities());

        return "accueil";
    }

    // =====================================================================
    //  Pages reservees a certains roles (portes interieures)
    // =====================================================================

    /** Le pilotage des projets : deux fonctions metier, plus l'administrateur. */
    @PreAuthorize("hasAnyRole('chef-de-projet', 'rpi', 'administrateur')")
    @GetMapping("/projets")
    public String pageProjets(Model modele) {
        modele.addAttribute("projets", PROJETS);
        return "projets";
    }

    /** L'encadrement. */
    @PreAuthorize("hasAnyRole('manager', 'administrateur')")
    @GetMapping("/equipe")
    public String pageEquipe(Model modele) {
        modele.addAttribute("equipe", EQUIPE);
        return "equipe";
    }

    /** L'administration : un seul role, sans exception. */
    @PreAuthorize("hasRole('administrateur')")
    @GetMapping("/admin")
    public String pageAdmin() {
        return "admin";
    }

    // =====================================================================
    //  Page de refus
    // =====================================================================

    /**
     * On y arrive apres une authentification REUSSIE mais insuffisante,
     * que le refus vienne de la porte d'entree ou d'une porte interieure.
     */
    @GetMapping("/acces-refuse")
    public String pageAccesRefuse(@AuthenticationPrincipal OidcUser utilisateur,
                                  Authentication authentification,
                                  Model modele) {

        if (utilisateur != null) {
            modele.addAttribute("nom", utilisateur.getFullName());
            modele.addAttribute("username", utilisateur.getPreferredUsername());
            modele.addAttribute("groupes", utilisateur.getClaimAsStringList("groups"));
            modele.addAttribute("roles", utilisateur.getClaimAsStringList("roles"));
            modele.addAttribute("autorites", authentification.getAuthorities());
        }
        return "acces-refuse";
    }
}
