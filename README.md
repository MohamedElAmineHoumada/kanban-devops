# Kanban : tableau de bord de suivi de projets (Groupe 6, DevOps II)

**Faculté Polydisciplinaire de Larache · Université Abdelmalek Essaâdi**

Application web Kanban : tableaux, colonnes, cartes déplaçables (glisser-déposer), historique des actions, export CSV/JSON.

**Stack :** React (Vite) · Spring Boot 3 (Java 17) · MySQL 8 · Docker · Jenkins · Kubernetes · Nagios

## Équipe

| Nom | Rôle |
|---|---|
| Mohamed El Amine Houmada | Membre du Groupe 6 |
| (à compléter) | |

## Structure
```
backend/      API REST Spring Boot (+ tests MockMvc/H2)
frontend/     Interface React servie par nginx (nginx relaie /api vers l'API)
k8s/          manifests Kubernetes
monitoring/   configuration Nagios
scripts/      healthcheck.sh (codes Nagios), load.sh (génère du trafic)
docs/img/     captures d'écran du README
```

## API
| Méthode | URL | Rôle |
|---|---|---|
| GET | `/api/version` | version + nom d'hôte (supervision, bascule) |
| GET/POST | `/api/boards` | lister / créer un tableau |
| GET/DELETE | `/api/boards/{id}` | tableau complet (colonnes + cartes) / suppression |
| POST | `/api/boards/{id}/columns` | ajouter une colonne `{name}` |
| DELETE | `/api/columns/{id}` | supprimer une colonne |
| POST | `/api/columns/{id}/cards` | ajouter une carte `{title, description}` |
| PUT | `/api/cards/{id}/move` | déplacer `{columnId, position}` |
| DELETE | `/api/cards/{id}` | supprimer une carte |
| GET | `/api/history` | 100 dernières actions |
| GET | `/api/export?format=csv\|json` | export des données |
| GET | `/actuator/health` | santé (sondes Kubernetes) |

## Plan du projet

| Étape | Contenu | Statut |
|---|---|---|
| 0 | Environnement WSL2 + Ubuntu + Docker Desktop | Fait |
| 1 | Dépôt GitHub, clé SSH, premier push | Fait |
| 2 | Git : branches, Pull Requests, tags `v1.0.0` et `v2.0.0` | En cours |
| 3 | Docker : v1 avec Docker Compose, tests Maven | En cours |
| 4 | v2 (recherche de cartes) et v1 + v2 côte à côte | À faire |
| 5 | Jenkins : pipeline build, tests, déploiement | À faire |
| 6 | Kubernetes : v1 et v2 simultanées, base partagée | À faire |
| 7 | Blue-Green : bascule, requêtes continues, rollback | À faire |
| 8 | Nagios : supervision et alertes | À faire |

### Scénario de démonstration
1. Modifier le code et pousser sur Git.
2. Jenkins construit, teste et déploie automatiquement.
3. Kubernetes fait tourner v1 et v2 en même temps.
4. `scripts/load.sh` envoie des requêtes en continu.
5. Bascule du trafic de v1 vers v2, sans erreur visible.
6. Retour arrière (rollback) vers v1.
7. Nagios supervise et signale toute anomalie pendant toute l'opération.

---

# Réalisation pas à pas

## Étape 0 : environnement

Le projet vit dans le système de fichiers Ubuntu (`~/projects/kanban`), jamais dans `/mnt/c` (lenteur, permissions, erreurs `^M`). Docker Desktop fournit le moteur, avec l'intégration WSL activée.

**WSL 2 :** la colonne VERSION doit afficher `2` (PowerShell).
```powershell
wsl -l -v
```
![WSL version](docs/img/01-wsl-version.png)

**Docker Desktop dans Ubuntu :**
```bash
docker version
docker run --rm hello-world
```
![Docker hello-world](docs/img/02-docker-hello.png)

## Étape 1 : dépôt GitHub et clé SSH

Configuration de Git (une seule fois) :
```bash
git config --global user.name "Mohamed El Amine Houmada"
git config --global user.email "aminehoumada2bac@gmail.com"
git config --global init.defaultBranch main
git config --global core.autocrlf input
```

Clé SSH (la clé publique `id_ed25519.pub` est ajoutée sur GitHub, la clé privée reste sur le PC) :
```bash
ssh-keygen -t ed25519 -C "aminehoumada2bac@gmail.com"
cat ~/.ssh/id_ed25519.pub
ssh -T git@github.com
```
![Connexion SSH à GitHub](docs/img/03-ssh-github.png)

Création du dépôt `kanban-devops` (vide, sans README) puis premier push :
```bash
git init
git add .
git commit -m "chore: import initial du projet Kanban"
git branch -M main
git remote add origin git@github.com:MohamedElAmineHoumada/kanban-devops.git
git push -u origin main
```
Le fichier `.env` contient les mots de passe : il n'est jamais versionné (seul `.env.example` l'est).

![Dépôt GitHub](docs/img/04-github-repo.png)

## Étape 2 : workflow Git et tags

Une branche par tâche, puis Pull Request vers `main`. Préfixes de commit : `feat:`, `fix:`, `ci:`, `docs:`, `chore:`.
```bash
git checkout main && git pull
git checkout -b feature/ma-tache
git add <fichiers> && git commit -m "feat: ..."
git push -u origin feature/ma-tache
```

La version 1 est marquée par un tag sur le commit initial :
```bash
git tag -a v1.0.0 -m "Version 1 (blue)"
git push origin v1.0.0
git log --oneline --decorate --graph --all
git tag
```
![Historique Git et tags](docs/img/05-git-log-tags.png)

## Étape 3 : Docker, version 1 (bleue)

Le code de la v1 est extrait du tag dans un dossier séparé, puis lancé avec Docker Compose :
```bash
git worktree add ~/projects/kanban-v1 v1.0.0
cp .env ~/projects/kanban-v1/.env
cd ~/projects/kanban-v1
WEB_PORT=8081 APP_VERSION=1.0 docker compose -p kanban-v1 up -d --build
docker compose -p kanban-v1 ps
```
Les trois services (`db`, `api`, `web`) doivent être `healthy` / `running`.

![docker compose ps](docs/img/06-v1-compose-ps.png)

**Application :** http://localhost:8081 affiche un bandeau **bleu**, la version 1.0 et pas de champ de recherche.

![Application v1](docs/img/07-v1-app.png)

**API et supervision :**
```bash
curl localhost:8081/api/version
./scripts/healthcheck.sh http://localhost:8081/api/version
```
![API version et healthcheck](docs/img/08-v1-api-version.png)

**Tests du backend** (conteneur Maven jetable, identique à ce que Jenkins exécutera) :
```bash
docker run --rm -v "$PWD/backend":/app -v "$HOME/.m2":/root/.m2 -w /app \
  maven:3.9-eclipse-temurin-17 mvn -B test
```
![Tests Maven](docs/img/09-v1-tests.png)

**Persistance :** les cartes survivent à un arrêt et un redémarrage (sans `-v`, qui supprimerait le volume).
```bash
docker compose -p kanban-v1 down
docker compose -p kanban-v1 up -d
```
![Persistance des données](docs/img/10-v1-persistence.png)

## Étape 4 : version 2 (verte) et côte à côte

La v2 ajoute une recherche de cartes (branche `feature/search-cards`, Pull Request, tag `v2.0.0`).

**Pull Request fusionnée :**
```bash
git checkout main && git pull
git tag -a v2.0.0 -m "Version 2 (green) : recherche de cartes"
git push origin v2.0.0
```
![Pull Request fusionnée](docs/img/11-v2-pull-request.png)

**Deux versions en même temps** (préparation du Blue-Green) :
```bash
WEB_PORT=8081 APP_VERSION=1.0 docker compose -p kanban-v1 up -d --build   # depuis ~/projects/kanban-v1
WEB_PORT=8082 APP_VERSION=2.0 docker compose -p kanban-v2 up -d --build   # depuis ~/projects/kanban
```

| URL | Version | Bandeau | Recherche |
|---|---|---|---|
| http://localhost:8081 | 1.0 | Bleu | Non |
| http://localhost:8082 | 2.0 | Vert | Oui |

![v1 et v2 côte à côte](docs/img/12-v1-v2-cote-a-cote.png)

## Étape 5 : Jenkins (CI/CD)

*À compléter : installation de Jenkins, Jenkinsfile (build, tests, déploiement), captures du pipeline.*

## Étape 6 : Kubernetes

*À compléter : manifestes `k8s/`, déploiements v1 et v2, base MySQL avec volume persistant, captures.*

## Étape 7 : Blue-Green

*À compléter : bascule du Service, requêtes continues avec `scripts/load.sh`, rollback, captures.*

## Étape 8 : Nagios

**Objectif :** surveiller en continu la disponibilité de v1, de v2, de leurs API et de leurs bases MySQL, et afficher une alerte visible dès qu'un élément tombe.

**Principe :** Nagios lance un programme à intervalle régulier et lit son code de sortie (0 = OK, 1 = WARNING, 2 = CRITICAL, 3 = UNKNOWN). `scripts/healthcheck.sh` renvoie 0 ou 2 et sert de commande `check_kanban`.

### Lancer Nagios

```bash
cd monitoring
docker compose -p nagios up -d
```

Interface : http://localhost:8888/nagios (les identifiants par défaut de l'image sont à changer et ne sont jamais écrits dans Git).

### Ce qui est surveillé

| Hôte | Service | Vérification |
| --- | --- | --- |
| kanban-v1 | Version v1 | `healthcheck.sh` sur `:8081/api/version` |
| kanban-v2 | Version v2 | `healthcheck.sh` sur `:8082/api/version` |
| kanban-v1 | API health v1 | `check_http` sur `/actuator/health` (réseau `kanban-v1_default`) |
| kanban-v2 | API health v2 | `check_http` sur `/actuator/health` (réseau `kanban-v2_default`) |
| kanban-db | MySQL v1 | `check_tcp` sur le port 3306 |
| kanban-db | MySQL v2 | `check_tcp` sur le port 3306 |

Nagios rejoint les réseaux Compose de v1 et v2, car nginx ne publie que `/api/` : `/actuator/health` et MySQL ne sont joignables que de l'intérieur de ces réseaux.

Les vérifications ont lieu chaque minute et un état CRITICAL est confirmé après 2 échecs. Un contact et un groupe `groupe6` (adresse fictive) reçoivent les notifications.

Validation de la configuration :

```bash
docker exec nagios /opt/nagios/bin/nagios -v /opt/nagios/etc/nagios.cfg
```

![Les 6 services Kanban en vert](docs/img/17-nagios-ok.png)

*Le service « HTTP » de l'hôte `localhost` est un check par défaut de l'image Nagios (sa propre page protégée répond 401) : il est sans rapport avec Kanban.*

### Simuler une panne

```bash
./scripts/panne.sh v2     # arrête l'API v2, puis la relance sur Entrée
```

Nagios passe en CRITICAL sur `Version v2` et `API health v2`.

![v2 en rouge après l'arrêt de l'API](docs/img/18-nagios-critical.png)

Après le redémarrage de l'API, tout revient au vert.

![Retour à OK](docs/img/19-nagios-retour-ok.png)

### Mesurer l'absence d'erreurs

`scripts/load.sh` envoie des requêtes en continu sur `/api/version` et affiche un bilan à l'arrêt (`Ctrl+C`) :

```bash
./scripts/load.sh http://localhost:8081
```

![Bilan de load.sh : 0 erreur](docs/img/20-load-bilan.png)

*À compléter après la fusion de `k8s/` : supervision de Kubernetes sur `:30080`.*

---

# Annexes

## Lancer le projet en local
```bash
cp .env.example .env          # puis modifier le mot de passe
docker compose up -d --build
```
Ouvrir http://localhost:8080. Vérifier : `curl localhost:8080/api/version`.

## Lancer sans Docker (développement)
```bash
docker run -d --name mysql-dev -p 3306:3306 -e MYSQL_ROOT_PASSWORD=root -e MYSQL_DATABASE=kanban mysql:8
cd backend && mvn spring-boot:run          # API sur :8080
cd frontend && npm install && npm run dev  # interface sur :5173
```
Tests du backend : `cd backend && mvn test` (base H2 en mémoire, MySQL non requis).