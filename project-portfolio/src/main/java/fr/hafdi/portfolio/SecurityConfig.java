package fr.hafdi.portfolio;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.authority.mapping.GrantedAuthoritiesMapper;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.OidcUserAuthority;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;

/**
 * La securite de l'application, en DEUX chaines distinctes.
 *
 *   @Order(1)  /api/**      pour les programmes : token Bearer, sans session
 *   @Order(2)  tout le reste pour les humains   : session, redirection vers Keycloak
 *
 * La premiere chaine dont le securityMatcher correspond au chemin demande
 * traite la requete ; les suivantes sont ignorees. L'ordre est donc decisif :
 * si la chaine web passait en premier, elle capterait /api/** et repondrait
 * aux programmes par une redirection HTML.
 */
@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    private static final String PREFIXE_GROUPE = "GROUPE_";
    private static final String PREFIXE_ROLE   = "ROLE_";

    public static final String GROUPE_REQUIS = PREFIXE_GROUPE + "acces-portefeuille-projets";

    // =====================================================================
    //  CHAINE 1 : l'API, pour les programmes
    // =====================================================================

    @Bean
    @Order(1)
    SecurityFilterChain chaineApi(HttpSecurity http) throws Exception {

        http
            // Cette chaine ne traite QUE les adresses commencant par /api/.
            // Sans cette ligne, elle capterait tout le site.
            .securityMatcher("/api/**")

            .authorizeHttpRequests(regles -> regles
                // Un seul role suffit pour toute l'API.
                .anyRequest().hasRole("service-lecture")
            )

            // L'application devient ici un SERVEUR DE RESSOURCES :
            // elle ne declenche aucune authentification, elle se contente de
            // verifier le token recu dans l'en-tete Authorization.
            //
            // La verification de signature se fait avec les cles publiques
            // du JWKS, decouvert automatiquement a partir de l'issuer-uri
            // declare dans application.yml.
            .oauth2ResourceServer(serveur -> serveur
                .jwt(jwt -> jwt.jwtAuthenticationConverter(convertisseurDeJeton()))
            )

            // Aucune session : chaque appel est independant et porte son token.
            // Sans cette ligne, Spring creerait un cookie de session a chaque
            // appel -- inutile, et une fuite de memoire sur une API chargee.
            .sessionManagement(session -> session
                .sessionCreationPolicy(SessionCreationPolicy.STATELESS)
            )

            // La protection CSRF defend contre l'usage abusif d'un COOKIE
            // envoye automatiquement par le navigateur. Ici il n'y a ni
            // cookie ni navigateur : le token est pose a la main dans un
            // en-tete. L'attaque n'existe pas, la protection n'a pas d'objet.
            .csrf(csrf -> csrf.disable());

        return http.build();
    }

    /**
     * Traduction des roles pour l'API.
     *
     * Attention : ce n'est PAS le meme mecanisme que pour les pages web.
     *
     *   pages web -> GrantedAuthoritiesMapper, qui lit l'id_token
     *   API       -> JwtAuthenticationConverter, qui lit l'access_token
     *
     * Et la source differe aussi. Le mapper "roles-realm" qu'on a cree est
     * attache au client project-portfolio : il ne s'applique donc PAS au token
     * de sirh-connector, qui n'a pas de claim "roles" a la racine.
     *
     * En revanche tout token Keycloak porte "realm_access.roles", fourni par
     * le client scope "roles" partage par tous les clients. C'est donc la
     * qu'on lit, ce qui rend cette API utilisable par n'importe quel client
     * du realm.
     */
    private JwtAuthenticationConverter convertisseurDeJeton() {
        JwtAuthenticationConverter convertisseur = new JwtAuthenticationConverter();

        convertisseur.setJwtGrantedAuthoritiesConverter(jeton -> {
            Object accesRealm = jeton.getClaim("realm_access");

            if (accesRealm instanceof Map<?, ?> carte
                    && carte.get("roles") instanceof Collection<?> roles) {
                return roles.stream()
                        .map(role -> (GrantedAuthority) new SimpleGrantedAuthority(PREFIXE_ROLE + role))
                        .toList();
            }
            return List.of();
        });

        return convertisseur;
    }

    // =====================================================================
    //  CHAINE 2 : les pages web, pour les humains
    // =====================================================================

    @Bean
    @Order(2)
    SecurityFilterChain chaineWeb(HttpSecurity http) throws Exception {

        http
            .authorizeHttpRequests(regles -> regles
                .requestMatchers("/", "/style.css", "/acces-refuse", "/.well-known/**").permitAll()
                // La porte d'entree. Les roles sont verifies page par page,
                // par les @PreAuthorize du controleur.
                .anyRequest().hasAuthority(GROUPE_REQUIS)
            )

            .oauth2Login(connexion -> connexion
                .defaultSuccessUrl("/accueil")
            )

            .exceptionHandling(exceptions -> exceptions
                .accessDeniedPage("/acces-refuse")
            )

            .logout(deconnexion -> deconnexion
                .logoutSuccessUrl("/")
            );

        return http.build();
    }

    /**
     * Traduction des autorites pour les pages web, a partir de l'id_token.
     * Spring detecte ce bean tout seul et l'applique apres chaque connexion.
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

    private void ajouterAutorites(Set<GrantedAuthority> resultat, Object valeurDuClaim, String prefixe) {
        if (valeurDuClaim instanceof Collection<?> liste) {
            liste.forEach(element ->
                resultat.add(new SimpleGrantedAuthority(prefixe + element)));
        }
    }
}
