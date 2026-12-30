# Keycloak IAM Lab

> Maquette d'une architecture de gestion des identites et des acces, construite
> avec Keycloak et une application Spring Boot, pour comprendre de bout en bout
> ce qui se passe derriere un SSO d'entreprise.

---

## Pourquoi ce projet

<!-- A REECRIRE AVEC TES MOTS. Quelques pistes :
     - pendant deux ans, j'ai developpe une application branchee au socle SSO
       d'un grand groupe : je consommais des tokens sans voir leur fabrication
     - ce depot reconstruit la meme architecture, mais vue du cote du
       fournisseur d'identite
     - chaque element configure ici correspond a un element que j'ai rencontre
       en production
-->

## Le cas d'usage

Une application metier interne, reservee aux membres d'une equipe, dont les
utilisateurs portent quatre roles distincts : `administrateur`, `chef-de-projet`,
`rpi`, `manager`. L'application ne stocke aucun mot de passe : l'authentification
est entierement deleguee au fournisseur d'identite.

| Besoin | Mecanisme IAM |
|---|---|
| Se connecter sans que l'appli gere de mot de passe | OpenID Connect, flow Authorization Code |
| Reserver l'acces a une population | Appartenance a un groupe |
| Donner des droits differents selon la fonction | RBAC, roles portes par le token |
| Laisser un service appeler une API sans utilisateur | OAuth2 client_credentials |
| Renforcer l'authentification | MFA par code a usage unique (TOTP) |
| Passer d'une application a l'autre sans se reconnecter | Session SSO |

## Le flux d'authentification

<!-- Le schema du flow Authorization Code arrive a l'etape 4. -->

## Architecture du depot

```
keycloak/        Le fournisseur d'identite (docker compose)
realm/           L'export du realm : utilisateurs, groupes, roles, clients
project-portfolio/  L application protegee (Spring Boot, port 8081)
app-second/      Une seconde application, pour demontrer le SSO
docs/            Schemas et notes
provisioning/    Connecteur de provisioning depuis un export SIRH (phase 2)
```

## Demarrage

```bash
docker compose -f keycloak/docker-compose.yml up -d
```

Console d'administration : http://localhost:8180 — compte `admin` / `admin`
(identifiants de developpement, definis dans le `docker-compose.yml`).

> Keycloak ecoute sur le port 8080 dans le conteneur, publie sur le **8180** de
> la machine hote. Cette adresse est celle que l'on retrouvera dans le champ
> `iss` des tokens.

## Notes de securite

Ce depot est une maquette de developpement et ne doit pas servir de modele de
deploiement :

- Keycloak tourne en `start-dev` : HTTP en clair, base H2 embarquee, pas de
  cluster. Un deploiement reel utilise `start` avec TLS, PostgreSQL et un
  `hostname` declare.
- Les identifiants d'administration sont volontairement triviaux.
- Aucun secret de client n'est versionne : les exports de realm publies ici ont
  leurs secrets remplaces par des valeurs de remplacement.

## Journal de construction

| Etape | Objet | Etat |
|---|---|---|
| 1 | Depot et lancement de Keycloak | fait |
| 2 | Realm, utilisateur et client confidentiel | fait |
| 3 | Application Spring Boot branchee en OIDC | fait |
| 4 | Lecture du JWT, verification via le JWKS | en cours |
| 5 | Acces conditionne par un groupe | a faire |
| 6 | Les quatre roles applicatifs | a faire |
| 7 | Client en client_credentials | a faire |
| 8 | MFA par code a usage unique | a faire |
| 9 | SSO entre deux applications | a faire |
| 10 | Documentation finale | a faire |
