package fr.hafdi.portfolio;

import java.util.Collection;
import java.util.HashSet;
import java.util.Set;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.authority.mapping.GrantedAuthoritiesMapper;
import org.springframework.security.oauth2.core.oidc.user.OidcUserAuthority;
import org.springframework.security.web.SecurityFilterChain;

/**
 * La politique d'acces de l'application.
 *
 * Le flow OpenID Connect lui-meme (URL d'autorisation, echange du code,
 * verification de la signature via le JWKS) est pris en charge par Spring
 * a partir du seul fichier application.yml. Rien de cela n'est ici.
 *
 * Ce fichier repond a deux questions :
 *   1. comment traduire le contenu du token en droits compris par Spring ?
 *   2. quelles adresses exigent quels droits ?
 */
@Configuration
public class SecurityConfig {

    /** Prefixe maison, pour distinguer plus tard les groupes des roles. */
    private static final String PREFIXE_GROUPE = "GROUPE_";

    /** Le groupe qui ouvre la porte de l'application. */
    public static final String GROUPE_REQUIS = PREFIXE_GROUPE + "acces-portefeuille-projets";

    /**
     * La traduction : du token vers les "autorites" de Spring Security.
     *
     * Spring ne sait pas ce qu'est un groupe Keycloak. Il ne connait que des
     * autorites, qui sont de simples chaines de caracteres portees par
     * l'utilisateur connecte. Ce bean lit la declaration "groups" de l'id_token
     * et en fabrique une autorite par groupe.
     *
     * C'est ce qui rend l'application independante de Keycloak : pour la
     * brancher sur un autre fournisseur d'identite, seule cette traduction
     * change.
     *
     * Spring detecte ce bean tout seul et l'applique apres chaque connexion.
     */
    @Bean
    GrantedAuthoritiesMapper traducteurDAutorites() {
        return autoritesDOrigine -> {

            // On garde ce que Spring avait deja mis (notamment OIDC_USER).
            Set<GrantedAuthority> resultat = new HashSet<>(autoritesDOrigine);

            autoritesDOrigine.stream()
                .filter(OidcUserAuthority.class::isInstance)
                .map(OidcUserAuthority.class::cast)
                .findFirst()
                .ifPresent(autoriteOidc -> {

                    // getClaim lit une declaration de l'id_token, par son nom.
                    // "groups" est exactement le "Token Claim Name" saisi
                    // dans le mapper cote Keycloak. Les deux doivent concorder.
                    Object groupes = autoriteOidc.getIdToken().getClaim("groups");

                    if (groupes instanceof Collection<?> liste) {
                        liste.forEach(groupe ->
                            resultat.add(new SimpleGrantedAuthority(PREFIXE_GROUPE + groupe)));
                    }
                });

            return resultat;
        };
    }

    @Bean
    SecurityFilterChain chaineDeSecurite(HttpSecurity http) throws Exception {

        http
            // --- 1. Qui peut acceder a quoi -------------------------------
            .authorizeHttpRequests(regles -> regles

                // Ouvertes a tous, y compris aux visiteurs non connectes.
                // /acces-refuse DOIT etre publique : sinon, refuser quelqu'un
                // declencherait un nouveau refus en tentant d'afficher la page
                // de refus, et ainsi de suite.
                .requestMatchers("/", "/style.css", "/acces-refuse", "/.well-known/**").permitAll()

                // Tout le reste exige non seulement d'etre authentifie,
                // mais d'appartenir au groupe.
                //
                // C'EST LA LIGNE QUI SEPARE AUTHENTIFICATION ET AUTORISATION.
                // Keycloak a dit "voici qui c'est". Cette ligne dit "il entre,
                // ou il n'entre pas". La decision est prise ici, pas la-bas.
                .anyRequest().hasAuthority(GROUPE_REQUIS)
            )

            // --- 2. Comment on authentifie --------------------------------
            .oauth2Login(connexion -> connexion
                // Sans le second argument "true", une page demandee avant la
                // connexion reste prioritaire (mecanisme de "saved request").
                .defaultSuccessUrl("/accueil")
            )

            // --- 3. Que faire quand l'acces est refuse --------------------
            // Sans cette ligne, l'utilisateur recoit une page 403 brute de
            // Tomcat, sans explication. On affiche une page qui dit clairement
            // ce qui se passe : authentifie, mais pas autorise.
            .exceptionHandling(exceptions -> exceptions
                .accessDeniedPage("/acces-refuse")
            )

            // --- 4. La deconnexion ----------------------------------------
            // Ne detruit que la session de CETTE application. La session SSO
            // de Keycloak reste ouverte.
            .logout(deconnexion -> deconnexion
                .logoutSuccessUrl("/")
            );

        return http.build();
    }
}
