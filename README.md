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

## Lancer avec Docker (recommandé)
```bash
cp .env.example .env          # puis modifier le mot de passe
docker compose up -d --build
```
Ouvrir http://localhost:8080. Vérifier : `curl localhost:8080/api/version`.

> Le fichier `.env` contient les mots de passe : il n'est jamais versionné (seul `.env.example` l'est).

## Deux versions en même temps (préparation Blue-Green)
```bash
WEB_PORT=8081 APP_VERSION=1.0 docker compose -p kanban-v1 up -d --build
WEB_PORT=8082 APP_VERSION=2.0 docker compose -p kanban-v2 up -d --build
```
Le bandeau est **bleu pour la v1** et **vert pour la v2** : on voit la bascule en direct.

La v1 est construite depuis le tag Git `v1.0.0`, dans un dossier séparé :
```bash
git worktree add ~/projects/kanban-v1 v1.0.0
cp .env ~/projects/kanban-v1/.env
cd ~/projects/kanban-v1
WEB_PORT=8081 APP_VERSION=1.0 docker compose -p kanban-v1 up -d --build
```

## Lancer sans Docker (développement)
```bash
docker run -d --name mysql-dev -p 3306:3306 -e MYSQL_ROOT_PASSWORD=root -e MYSQL_DATABASE=kanban mysql:8
cd backend && mvn spring-boot:run          # API sur :8080
cd frontend && npm install && npm run dev  # interface sur :5173
```
Tests du backend : `cd backend && mvn test` (base H2 en mémoire, MySQL non requis).

Sans Java installé, les tests tournent dans un conteneur jetable :
```bash
docker run --rm -v "$PWD/backend":/app -v "$HOME/.m2":/root/.m2 -w /app \
  maven:3.9-eclipse-temurin-17 mvn -B test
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

## Workflow Git

Une branche par tâche, puis Pull Request vers `main`. Préfixes de commit : `feat:`, `fix:`, `ci:`, `docs:`, `chore:`.

```bash
git checkout main && git pull
git checkout -b feature/ma-tache
git add . && git commit -m "feat: ..."
git push -u origin feature/ma-tache
```

Versions : `v1.0.0` (blue, sans recherche) et `v2.0.0` (green, avec recherche de cartes).

## Captures d'écran

### Étapes 0 à 2 : environnement et Git
![WSL version](docs/img/01-wsl-version.png)
![Docker hello-world](docs/img/02-docker-hello.png)
![Connexion SSH à GitHub](docs/img/03-ssh-github.png)
![Dépôt GitHub](docs/img/04-github-repo.png)
![Historique Git et tags](docs/img/05-git-log-tags.png)

### Étape 3 : version 1 (bleue)
![docker compose ps](docs/img/06-v1-compose-ps.png)
![Application v1](docs/img/07-v1-app.png)
![API version et healthcheck](docs/img/08-v1-api-version.png)
![Tests Maven](docs/img/09-v1-tests.png)
![Persistance des données](docs/img/10-v1-persistence.png)

### Étape 4 : version 2 (verte)
![Pull Request fusionnée](docs/img/11-v2-pull-request.png)
![v1 et v2 côte à côte](docs/img/12-v1-v2-cote-a-cote.png)

### Étapes 5 à 8 : à compléter
Jenkins, Kubernetes, Blue-Green et Nagios seront documentés au fil du projet.