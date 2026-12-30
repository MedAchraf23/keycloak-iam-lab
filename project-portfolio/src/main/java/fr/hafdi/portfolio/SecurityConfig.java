package fr.hafdi.portfolio;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;

/**
 * La politique d'acces de l'application.
 *
 * Tout ce qui concerne le flow OpenID Connect (construire l'URL d'autorisation,
 * recevoir le code, l'echanger contre des tokens, verifier la signature avec le
 * JWKS) est pris en charge par Spring a partir du fichier application.yml.
 * Il n'y a donc RIEN de tout cela a ecrire ici.
 *
 * Ce fichier repond a deux questions : quelles adresses sont publiques,
 * et ou atterrit l'utilisateur une fois connecte.
 */
@Configuration
public class SecurityConfig {

    @Bean
    SecurityFilterChain chaineDeSecurite(HttpSecurity http) throws Exception {

        http
            // --- 1. Qui peut acceder a quoi -------------------------------
            .authorizeHttpRequests(regles -> regles
                // La page d'accueil publique et la feuille de style : ouvertes a tous.
                // Le chemin /.well-known/ est, par convention (RFC 8615), un espace reserve
                // aux metadonnees publiques d un site. C est la que vit le document de
                // decouverte de Keycloak, et c est la que Chrome DevTools sonde un fichier
                // de configuration quand il est ouvert sur localhost.
                // Sans cette ligne, cette requete est interceptee, mise de cote comme
                // "saved request", puis rejouee apres la connexion -- et l utilisateur
                // atterrit sur une page 404 au lieu de son accueil.
                .requestMatchers("/", "/style.css", "/.well-known/**").permitAll()
                // Tout le reste exige une authentification.
                // A ce stade, "authentifie" suffit : on ne regarde pas encore
                // les groupes ni les roles. Ce sera les etapes suivantes.
                .anyRequest().authenticated()
            )

            // --- 2. Comment on authentifie --------------------------------
            // Cette configuration branche le Standard flow.
            // Concretement, Spring expose automatiquement deux adresses :
            //   /oauth2/authorization/keycloak    -> demarre le flow (l'URL qu'on a
            //                                        construite a la main)
            //   /login/oauth2/code/keycloak       -> recoit le code et fait l'echange
            .oauth2Login(connexion -> connexion

                // Ou envoyer l'utilisateur APRES une connexion reussie, lorsqu'il
                // n'avait rien demande de particulier -- par exemple un clic sur
                // "Se connecter" depuis la page publique.
                //
                // Important : on n'ajoute PAS le second argument "true".
                // Sans lui, une page demandee avant la connexion reste prioritaire.
                // Si quelqu'un vise /projets, se fait intercepter, puis s'authentifie,
                // il arrive bien sur /projets : Spring avait mis cette requete de cote
                // (saved request) au moment de l'intercepter, et la rejoue.
                // Avec "true", on ecraserait cette intention et tout le monde
                // atterrirait toujours sur /accueil.
                .defaultSuccessUrl("/accueil")
            )

            // --- 3. La deconnexion ----------------------------------------
            // ATTENTION : ceci ne detruit que la session de CETTE application.
            // La session SSO de Keycloak, elle, reste ouverte : un nouveau clic
            // sur "Se connecter" repassera sans formulaire.
            // On traitera la deconnexion globale (end_session_endpoint) a l'etape SSO.
            .logout(deconnexion -> deconnexion
                .logoutSuccessUrl("/")
            );

        return http.build();
    }
}
