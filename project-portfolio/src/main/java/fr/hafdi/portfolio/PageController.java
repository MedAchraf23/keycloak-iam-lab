package fr.hafdi.portfolio;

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
     * Page protegee.
     *
     * Le parametre annote @AuthenticationPrincipal est injecte par Spring :
     * c'est l'utilisateur authentifie, construit A PARTIR DE L'ID_TOKEN.
     * Si personne n'est connecte, cette methode n'est jamais appelee -- la
     * chaine de filtres a deja redirige vers Keycloak avant d'arriver ici.
     */
    @GetMapping("/accueil")
    public String pageAccueil(@AuthenticationPrincipal OidcUser utilisateur, Model modele) {

        // Chacune de ces valeurs vient d'une declaration ("claim") de l'id_token,
        // celui-la meme qu'on a decode a la main dans PowerShell.
        modele.addAttribute("nom",      utilisateur.getFullName());          // name
        modele.addAttribute("username", utilisateur.getPreferredUsername()); // preferred_username
        modele.addAttribute("email",    utilisateur.getEmail());             // email
        modele.addAttribute("sub",      utilisateur.getSubject());           // sub

        // Toutes les declarations, en vrac, pour pouvoir les regarder.
        modele.addAttribute("declarations", utilisateur.getClaims());

        return "accueil";
    }
}
