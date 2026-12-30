package fr.hafdi.portfolio;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Les pages de l'application.
 */
@Controller
public class PageController {

    /** Page publique. Aucune authentification requise. */
    @GetMapping("/")
    public String pagePublique() {
        return "index";
    }

    /**
     * Page reservee aux membres du groupe.
     *
     * Deux parametres sont injectes par Spring :
     *   - OidcUser       : l'utilisateur construit A PARTIR DE L'ID_TOKEN
     *   - Authentication : l'etat d'authentification, qui porte les autorites
     *
     * Si l'appelant n'est pas membre du groupe, cette methode n'est jamais
     * atteinte : la chaine de filtres a deja renvoye vers /acces-refuse.
     */
    @GetMapping("/accueil")
    public String pageAccueil(@AuthenticationPrincipal OidcUser utilisateur,
                              Authentication authentification,
                              Model modele) {

        // Chacune de ces valeurs vient d'une declaration de l'id_token.
        modele.addAttribute("nom",      utilisateur.getFullName());
        modele.addAttribute("username", utilisateur.getPreferredUsername());
        modele.addAttribute("email",    utilisateur.getEmail());
        modele.addAttribute("sub",      utilisateur.getSubject());

        // Toutes les declarations, en vrac.
        modele.addAttribute("declarations", utilisateur.getClaims());

        // Les autorites Spring, c'est-a-dire le RESULTAT de la traduction
        // faite par le bean traducteurDAutorites de SecurityConfig.
        // Les comparer au claim "groups" ci-dessus rend la traduction visible.
        modele.addAttribute("autorites", authentification.getAuthorities());

        return "accueil";
    }

    /**
     * Page de refus.
     *
     * On y arrive apres une authentification REUSSIE mais insuffisante.
     * L'utilisateur est donc connu : on peut le nommer, ce qui rend le
     * message bien plus utile qu'un 403 anonyme.
     *
     * Le parametre peut etre null si quelqu'un ouvre cette adresse sans
     * etre connecte, d'ou le "required = false" implicite de l'annotation.
     */
    @GetMapping("/acces-refuse")
    public String pageAccesRefuse(@AuthenticationPrincipal OidcUser utilisateur,
                                  Model modele) {

        if (utilisateur != null) {
            modele.addAttribute("nom", utilisateur.getFullName());
            modele.addAttribute("username", utilisateur.getPreferredUsername());
            modele.addAttribute("groupes", utilisateur.getClaimAsStringList("groups"));
        }
        return "acces-refuse";
    }
}
