package fr.hafdi.portfolio;

import java.util.Collection;
import java.util.HashSet;
import java.util.Set;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.authority.mapping.GrantedAuthoritiesMapper;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.OidcUserAuthority;
import org.springframework.security.web.SecurityFilterChain;

/**
 * La politique d'acces de l'application.
 *
 * Deux niveaux de controle y sont poses :
 *
 *   1. LA PORTE D'ENTREE, ici dans la chaine de filtres : il faut appartenir
 *      au groupe pour acceder a quoi que ce soit.
 *
 *   2. LES PORTES INTERIEURES, dans PageController, via @PreAuthorize :
 *      chaque page exige en plus un ou plusieurs roles.
 *
 * @EnableMethodSecurity active ce second niveau. Sans cette annotation,
 * les @PreAuthorize du controleur seraient purement decoratifs -- et tout
 * le monde entrerait partout. C'est une erreur frequente et silencieuse.
 */
@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    private static final String PREFIXE_GROUPE = "GROUPE_";

    /**
     * Prefixe impose par Spring Security.
     *
     * Quand on ecrit hasRole("administrateur"), Spring cherche en realite
     * une autorite nommee "ROLE_administrateur". Le prefixe est ajoute
     * automatiquement. Il faut donc le poser nous-memes a la traduction,
     * sinon rien ne correspondra jamais.
     */
    private static final String PREFIXE_ROLE = "ROLE_";

    public static final String GROUPE_REQUIS = PREFIXE_GROUPE + "acces-portefeuille-projets";

    /**
     * La traduction : du contenu du token vers les autorites de Spring.
     *
     * Deux declarations sont lues, toutes deux placees dans l'id_token par un
     * mapper configure cote Keycloak :
     *
     *   "groups" : ["acces-portefeuille-projets"]  ->  GROUPE_acces-portefeuille-projets
     *   "roles"  : ["chef-de-projet", ...]         ->  ROLE_chef-de-projet, ...
     *
     * C'est le seul endroit de l'application qui connaisse le vocabulaire de
     * Keycloak. Tout le reste du code ne manipule que des autorites Spring.
     */
    @Bean
    GrantedAuthoritiesMapper traducteurDAutorites() {
        return autoritesDOrigine -> {

            Set<GrantedAuthority> resultat = new HashSet<>(autoritesDOrigine);

            autoritesDOrigine.stream()
                .filter(OidcUserAuthority.class::isInstance)
                .map(OidcUserAuthority.class::cast)
                .findFirst()
                .ifPresent(autoriteOidc -> {
                    OidcIdToken jeton = autoriteOidc.getIdToken();
                    ajouterAutorites(resultat, jeton.getClaim("groups"), PREFIXE_GROUPE);
                    ajouterAutorites(resultat, jeton.getClaim("roles"),  PREFIXE_ROLE);
                });

            return resultat;
        };
    }

    /**
     * Transforme une declaration du token en autorites prefixees.
     *
     * Le test "instanceof Collection" n'est pas une precaution de style :
     * si l'utilisateur n'a aucun groupe ni aucun role, Keycloak n'ecrit pas
     * la declaration du tout et getClaim renvoie null.
     */
    private void ajouterAutorites(Set<GrantedAuthority> resultat, Object valeurDuClaim, String prefixe) {
        if (valeurDuClaim instanceof Collection<?> liste) {
            liste.forEach(element ->
                resultat.add(new SimpleGrantedAuthority(prefixe + element)));
        }
    }

    @Bean
    SecurityFilterChain chaineDeSecurite(HttpSecurity http) throws Exception {

        http
            .authorizeHttpRequests(regles -> regles

                // Ouvertes a tous. /acces-refuse DOIT etre publique, sinon
                // refuser quelqu'un declencherait un refus en cascade.
                .requestMatchers("/", "/style.css", "/acces-refuse", "/.well-known/**").permitAll()

                // LA PORTE D'ENTREE. Les roles ne sont PAS verifies ici :
                // ils le sont page par page, dans le controleur.
                .anyRequest().hasAuthority(GROUPE_REQUIS)
            )

            .oauth2Login(connexion -> connexion
                .defaultSuccessUrl("/accueil")
            )

            // Vaut pour les deux niveaux : un refus venant de la chaine de
            // filtres comme un refus venant d'un @PreAuthorize aboutit ici.
            .exceptionHandling(exceptions -> exceptions
                .accessDeniedPage("/acces-refuse")
            )

            .logout(deconnexion -> deconnexion
                .logoutSuccessUrl("/")
            );

        return http.build();
    }
}
