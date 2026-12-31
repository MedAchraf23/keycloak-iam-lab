# Keycloak IAM Lab

> Maquette d'une architecture de gestion des identités et des accès, construite
> avec Keycloak et une application Spring Boot, pour comprendre de bout en bout
> ce qui se passe derrière un SSO d'entreprise.

---

## Pourquoi ce projet

Pendant deux ans d'alternance, j'ai développé une application branchée sur le
socle SSO d'un grand groupe. Je consommais des tokens, je lisais des rôles, je
redirigeais vers une page de connexion que je n'avais pas écrite — sans jamais
voir comment tout cela était fabriqué de l'autre côté.

Ce dépôt reconstruit la même architecture, mais **vue depuis le fournisseur
d'identité**. Chaque élément configuré ici correspond à un élément que j'ai
rencontré en production : le groupe qui conditionne l'accès, les rôles qui
pilotent l'affichage, le compte de service qui tourne la nuit.

L'objectif n'était pas de livrer une application, mais de ne plus avoir de zone
d'ombre entre le clic sur « Se connecter » et la page qui s'affiche.

## Le cas d'usage

Un portefeuille de projets interne, réservé aux membres d'une équipe, dont les
utilisateurs portent quatre rôles distincts : `administrateur`, `chef-de-projet`,
`rpi` (responsable pilotage intégration) et `manager`.

**L'application ne stocke aucun mot de passe.** Elle n'en voit jamais un seul.

| Besoin | Mécanisme IAM | État |
|---|---|---|
| Se connecter sans que l'application gère de mot de passe | OpenID Connect, flow Authorization Code | fait |
| Réserver l'accès à une population | appartenance à un groupe | fait |
| Donner des droits différents selon la fonction | RBAC, rôles portés par le token | fait |
| Laisser un programme appeler une API, sans utilisateur | OAuth2 `client_credentials` | fait |
| Renforcer l'authentification | MFA par code à usage unique (TOTP) | prévu |
| Passer d'une application à l'autre sans se reconnecter | session SSO | prévu |

## Le flux d'authentification

Le cœur du projet. Aucun mot de passe ne transite par l'application : le seul
site qui affiche le champ de saisie est Keycloak, sur son propre domaine.

```
Navigateur              Portail (8081)            Keycloak (8180)
    |                        |                          |
    |--- GET /accueil ------>|                          |
    |<-- 302 ----------------|                          |
    |                        |                          |
    |--- GET /auth?client_id=project-portfolio&... ---->|
    |                        |                          |
    |<-- formulaire de connexion -----------------------|
    |--- identifiants --------------------------------->|
    |<-- 302 vers /login/oauth2/code/keycloak?code=... -|
    |                        |                          |
    |--- GET le callback --->|                          |
    |                        |                          |
    |                        |=== POST /token =========>|   canal arrière
    |                        |    code + client_secret  |   (de serveur
    |                        |<== id_token              |    à serveur,
    |                        |    access_token          |    hors du
    |                        |    refresh_token ========|    navigateur)
    |                        |                          |
    |<-- 302 vers /accueil --|                          |
```

**Les cinq protections de ce flux :**

1. Le mot de passe n'est saisi que sur le domaine de Keycloak — l'application ne
   peut pas le capturer, même si elle le voulait.
2. Le `code` renvoyé dans l'URL est à usage unique et expire en quelques
   secondes. Intercepté, il ne sert presque à rien.
3. L'échange du `code` contre les tokens se fait **de serveur à serveur**, avec
   le `client_secret`. Les tokens ne passent jamais par la barre d'adresse.
4. Le paramètre `state` lie la réponse à la demande, ce qui bloque le rejeu.
5. La signature des tokens est vérifiable hors-ligne grâce au JWKS.

**Les trois tokens :**

| Token | Pour qui | Contenu | Durée |
|---|---|---|---|
| `id_token` | l'application | qui est l'utilisateur | 5 min |
| `access_token` | les API appelées | ce qu'il a le droit de faire | 5 min |
| `refresh_token` | Keycloak seul | de quoi en redemander | 30 min |

L'`id_token` et l'`access_token` sont signés en **RS256** : Keycloak signe avec
sa clé privée, n'importe qui vérifie avec la clé publique publiée au JWKS. Le
`refresh_token`, lui, est signé en **HS512** — une clé symétrique suffit, puisque
Keycloak est le seul à devoir le relire.

## Ce qui est configuré dans Keycloak

Realm : **`entreprise-demo`**. Le realm `master` ne sert qu'à l'administration.

### Utilisateurs

| Utilisateur | Groupe | Rôles | Sert à démontrer |
|---|---|---|---|
| `achraf.hafdi` | `acces-portefeuille-projets` | `chef-de-projet`, `administrateur` | le cas nominal |
| `thomas.leroy` | aucun | aucun | **authentifié mais pas autorisé** |

Le second compte est le plus intéressant. Il se connecte sans problème — ses
identifiants sont valides — et se fait refuser l'entrée du portail. C'est la
distinction entre *authentification* (qui es-tu) et *autorisation* (as-tu le
droit), et c'est l'incident de support le plus fréquent sur un socle SSO.

### Clients

| Client | Type | Flow | Rôle dans la maquette |
|---|---|---|---|
| `project-portfolio` | confidentiel | Authorization Code | l'application web |
| `sirh-connector` | confidentiel | `client_credentials` | un programme, sans utilisateur |

`Direct access grants` est **volontairement décoché** sur les deux : ce flow
permet à l'application d'envoyer directement le mot de passe à Keycloak. Il
existe pour des cas historiques et l'OAuth 2.1 le déconseille formellement.

`Standard flow` est décoché sur `sirh-connector` : ce client ne verra jamais de
navigateur, lui laisser cette capacité serait lui donner un pouvoir sans usage.

### Mappers

Un token ne contient que ce qu'un mapper y a mis. Deux ont été ajoutés sur
`project-portfolio` :

| Mapper | Type | Claim produit |
|---|---|---|
| `groupes` | Group Membership | `groups` |
| `roles-realm` | User Realm Role | `roles` |

Ces mappers sont attachés au client `project-portfolio` : ils ne s'appliquent
donc **pas** aux tokens de `sirh-connector`. C'est pourquoi l'API lit
`realm_access.roles`, fourni par le client scope `roles` partagé par tout le
realm, plutôt que le claim `roles` propre au portail.

## Les deux chaînes de sécurité

La même application Spring Boot expose deux portes, qui ne se parlent pas :

| | Pages web | API |
|---|---|---|
| Chemins | `/accueil`, `/projets`, `/equipe`, `/admin` | `/api/**` |
| Identification | cookie de session | `Authorization: Bearer` |
| Si non authentifié | redirection vers Keycloak | **401**, rien d'autre |
| Session serveur | oui | non (`STATELESS`) |
| Protection CSRF | oui | sans objet : pas de cookie |

Une session valide ne donne **aucun** accès à l'API, et un token Bearer n'ouvre
aucune page. C'est l'architecture courante d'une application d'entreprise : un
front pour les humains, une API pour les programmes, le même IdP pour les deux.

### Deux niveaux de contrôle

L'autorisation se joue à deux endroits distincts :

1. **La chaîne de filtres** vérifie l'appartenance au groupe. C'est la porte
   d'entrée : sans elle, aucune page protégée n'est atteignable.
2. **Les annotations `@PreAuthorize`** vérifient le rôle, méthode par méthode.

Les liens de navigation restent **visibles de tous**, volontairement. Un
utilisateur sans le rôle `administrateur` voit le lien `/admin` et se fait
refuser par le serveur s'il clique. Masquer un lien est du confort d'affichage,
jamais une mesure de sécurité — la décision appartient au serveur.

## Démarrage

### 1. Keycloak

```bash
docker compose -f keycloak/docker-compose.yml up -d
```

Console d'administration : <http://localhost:8180> — compte `admin` / `admin`.

> Keycloak écoute sur le port 8080 dans le conteneur, publié sur le **8180** de
> la machine hôte. Cette adresse est celle que l'on retrouve dans le champ `iss`
> des tokens.

### 2. L'application

Le secret du client est lu dans une variable d'environnement, jamais dans un
fichier versionné. Copier `.env.example` vers `.env` et y coller le secret relevé
dans **Clients → project-portfolio → Credentials**, puis :

```powershell
cd project-portfolio
$env:KEYCLOAK_CLIENT_SECRET = "<le secret>"
./mvnw spring-boot:run
```

L'application répond sur <http://localhost:8081>.

### 3. Vérifier l'API en client_credentials

```powershell
$b = @{ grant_type = "client_credentials"; client_id = "sirh-connector"; client_secret = "<le secret>" }
$t = Invoke-RestMethod -Method Post -Uri "http://localhost:8180/realms/entreprise-demo/protocol/openid-connect/token" -Body $b
Invoke-RestMethod -Uri "http://localhost:8081/api/projets" -Headers @{ Authorization = "Bearer $($t.access_token)" }
```

La même adresse appelée sans token renvoie **401**, et non une redirection.

## Notes de sécurité

Ce dépôt est une maquette de développement et **ne doit pas servir de modèle de
déploiement**. Les écarts sont assumés et documentés :

| Dans ce lab | En production |
|---|---|
| `start-dev` : HTTP en clair, base H2 embarquée | `start` avec TLS, PostgreSQL, `hostname` déclaré |
| Compte d'administration `admin` / `admin` | compte nominatif, mot de passe fort, MFA obligatoire |
| Secrets dans un `.env` local | coffre-fort (Vault, un gestionnaire de secrets managé) |
| Redirect URI `http://localhost:8081/*` | l'URI exacte du callback, sans joker |
| Secret partagé pour le compte de service | mTLS ou `private_key_jwt` |

**Aucun secret n'est versionné.** Le `.gitignore` exclut `.env` dès sa première
section, et un export de realm publié ici aurait ses secrets remplacés par des
marqueurs. Un secret retrouvé dans un historique Git est un secret compromis :
il faut le régénérer, pas seulement le retirer du fichier.

### Le cas particulier du compte de service

Un client en `client_credentials` détient un secret qui ouvre une porte **sans
aucune interaction humaine, en permanence**. Pas de MFA possible, pas d'alerte
« connexion inhabituelle », personne pour signaler un usage anormal. Les
contre-mesures usuelles :

- le strict minimum de rôles — c'est là que le moindre privilège est le plus
  souvent bafoué ;
- une rotation régulière du secret ;
- la journalisation des appels : Keycloak inscrit l'adresse source dans le token
  (`clientAddress`), ce qui est souvent le seul indice en cas de fuite.

## Architecture du dépôt

```
keycloak/            Le fournisseur d'identité (docker compose)
project-portfolio/   L'application protégée (Spring Boot, port 8081)
  src/main/java/fr/hafdi/portfolio/
    SecurityConfig.java    Les deux chaînes de sécurité
    PageController.java    Les pages web et leurs @PreAuthorize
    ApiController.java     L'API protégée par token
    DonneesDemo.java       Données de démonstration, partagées
.env.example         Modèle de configuration, sans secret
```

## Journal de construction

| Étape | Objet | État |
|---|---|---|
| 1 | Dépôt et lancement de Keycloak | fait |
| 2 | Realm, utilisateur et client confidentiel | fait |
| 3 | Application Spring Boot branchée en OIDC | fait |
| 4 | Lecture du JWT, vérification via le JWKS | fait |
| 5 | Accès conditionné par un groupe | fait |
| 6 | Les quatre rôles applicatifs | fait |
| 7 | Client en `client_credentials` et API protégée | fait |
| 8 | MFA par code à usage unique | à faire |
| 9 | SSO entre deux applications | à faire |
| 10 | Export du realm et documentation finale | à faire |

## Suite prévue

**Un connecteur de provisioning.** Il lira un export SIRH (arrivées, changements
de poste, départs) et appellera l'**API d'administration de Keycloak** pour créer,
mettre à jour et désactiver les comptes — en s'authentifiant avec le client
`sirh-connector` déjà en place.

C'est le prolongement naturel du projet : sans provisioning automatique, les
comptes des personnes parties restent actifs, parfois des mois. C'est le premier
point que cherche un auditeur, et il en trouve presque toujours.
