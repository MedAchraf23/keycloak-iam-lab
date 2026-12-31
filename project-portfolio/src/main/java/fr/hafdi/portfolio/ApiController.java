package fr.hafdi.portfolio;

import java.util.List;
import java.util.Map;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * L'API, destinee aux programmes et non aux humains.
 *
 * @RestController (et non @Controller) : chaque methode renvoie directement
 * des donnees, serialisees en JSON, au lieu du nom d'un gabarit HTML.
 *
 * Aucune annotation @PreAuthorize ici : le role exige est verifie par la
 * chaine de securite dediee, dans SecurityConfig. Pour une API dont toutes
 * les routes demandent le meme droit, c'est plus lisible qu'une annotation
 * repetee sur chaque methode.
 */
@RestController
@RequestMapping("/api")
public class ApiController {

    /** La liste des projets, en JSON. */
    @GetMapping("/projets")
    public List<DonneesDemo.Projet> projets() {
        return DonneesDemo.PROJETS;
    }

    /**
     * Qui suis-je, du point de vue de l'API.
     *
     * Le parametre injecte est un Jwt, et non un OidcUser comme dans les
     * pages web. La difference n'est pas cosmetique :
     *
     *   OidcUser : il y a une personne, construite a partir de l'id_token
     *   Jwt      : il y a un access_token, et peut-etre personne derriere
     *
     * Cette route sert a verifier, depuis PowerShell, quelle identite
     * l'API a reellement reconnue.
     */
    @GetMapping("/moi")
    public Map<String, Object> moi(@AuthenticationPrincipal Jwt jeton) {
        return Map.of(
            "appelant",  jeton.getClaimAsString("preferred_username"),
            "client_id", jeton.getClaimAsString("azp"),
            "sub",       jeton.getSubject(),
            "emis_par",  jeton.getIssuer().toString(),
            "expire_a",  String.valueOf(jeton.getExpiresAt())
        );
    }
}
