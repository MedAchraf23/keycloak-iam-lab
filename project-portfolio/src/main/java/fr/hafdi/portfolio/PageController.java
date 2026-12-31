package fr.hafdi.portfolio;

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
        modele.addAttribute("projets", DonneesDemo.PROJETS);
        return "projets";
    }

    /** L'encadrement. */
    @PreAuthorize("hasAnyRole('manager', 'administrateur')")
    @GetMapping("/equipe")
    public String pageEquipe(Model modele) {
        modele.addAttribute("equipe", DonneesDemo.EQUIPE);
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
