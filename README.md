# Kanban : tableau de bord de suivi de projets (Groupe 6, DevOps II)

**Faculté Polydisciplinaire de Larache · Université Abdelmalek Essaâdi**

Application web Kanban : tableaux, colonnes, cartes déplaçables (glisser-déposer), historique des actions, export CSV/JSON.

**Stack :** React (Vite) · Spring Boot 3 (Java 17) · MySQL 8 · Docker · Jenkins · Kubernetes · Nagios

## Équipe

| Nom | Rôle |
|---|---|
| Mohamed El Amine Houmada | Jenkins, pipeline CI/CD et Blue-Green |
| Reda QALQOL | Kubernetes : déploiements v1/v2, MySQL persistant, Service de bascule |
| Zaid RABAH | Nagios : supervision et alertes |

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
| 6 | Kubernetes : v1 et v2 simultanées, base partagée | Fait |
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

**Objectif :** faire tourner la v1 (blue) et la v2 (green) en même temps dans Kubernetes, avec une seule base MySQL sur un volume persistant. Seul le Service `kanban-web` décide quelle couleur reçoit le trafic.

### Cluster et images

Docker Desktop → Settings → Kubernetes → **Enable Kubernetes** (mode **kubeadm** : le cluster voit directement les images construites avec `docker build`).

```bash
kubectl config use-context docker-desktop
kubectl get nodes        # docker-desktop   Ready   control-plane
```

Les manifestes utilisent des noms d'images stables, construits depuis les tags `v1.0.0` et `v2.0.0` (worktrees `~/projects/kanban-v1` et `~/projects/kanban-v2`, cf. étape 3) :

```bash
docker build -t kanban-api:1.0 ~/projects/kanban-v1/backend
docker build -t kanban-web:1.0 ~/projects/kanban-v1/frontend
docker build -t kanban-api:2.0 ~/projects/kanban-v2/backend
docker build -t kanban-web:2.0 ~/projects/kanban-v2/frontend
```

### Secret MySQL (jamais dans Git)

`k8s/examples/mysql-secret.example.yaml` n'est qu'un modèle : `kubectl apply -f k8s/` ne lit pas les sous-dossiers, et `.gitignore` ignore `k8s/*secret*.yaml`. Chaque membre crée le vrai Secret avec le mot de passe de son `.env` :

```bash
kubectl apply -f k8s/00-namespace.yaml
source .env
kubectl -n kanban create secret generic mysql-secret \
  --from-literal=MYSQL_ROOT_PASSWORD="$DB_ROOT_PASSWORD"
```

### Les manifestes (`kubectl apply -f k8s/`)

Les fichiers sont numérotés pour être appliqués dans l'ordre :

| Fichier | Contenu |
|---|---|
| `00-namespace.yaml` | Namespace `kanban` |
| `02-api-configmap.yaml` | `api-config` : URL JDBC vers `mysql:3306`, utilisateur |
| `03-mysql-pvc.yaml` | PVC `mysql-data` (1 Gi, `ReadWriteOnce`) |
| `04-mysql-deployment.yaml` | MySQL 8, stratégie `Recreate`, volume `/var/lib/mysql`, mot de passe par `secretKeyRef` |
| `05-mysql-service.yaml` | Service `mysql` (3306) |
| `10-api-blue.yaml` | Deployment `api-blue` (2 pods, `kanban-api:1.0`, `APP_VERSION=1.0`) + Service `kanban-api-blue` |
| `11-api-green.yaml` | Deployment `api-green` (2 pods, `kanban-api:2.0`, `APP_VERSION=2.0`) + Service `kanban-api-green` |
| `20-web-blue.yaml` | Deployment `web-blue` (`kanban-web:1.0`) + ConfigMap nginx qui relaie `/api/` vers `kanban-api-blue` |
| `21-web-green.yaml` | Deployment `web-green` (`kanban-web:2.0`) + ConfigMap nginx qui relaie `/api/` vers `kanban-api-green` |
| `30-web-service.yaml` | Service `kanban-web`, NodePort **30080**, sélecteur `app=kanban, tier=web, version=blue` |

Tous les objets portent `app: kanban` ; le label `tier` sépare les pods `web`, `api` et `db`, et `version` porte la couleur `blue` ou `green`. Sans `tier`, le Service `kanban-web` sélectionnerait aussi les pods de l'API.

```bash
kubectl apply -f k8s/
kubectl -n kanban get pods,svc,pvc
```

![Pods, services et PVC après le déploiement](docs/img/13-k8s-pods.png)

### La bascule Blue-Green

Le Service `kanban-web` ne connaît pas les pods par leur nom : il sélectionne leurs **labels**. Changer `version: blue` en `version: green` dans son sélecteur déplace tout le trafic d'un coup, sans arrêter l'ancienne couleur.

```bash
curl localhost:30080/api/version
# {"version":"1.0","host":"api-blue-..."} — bandeau bleu, pas de recherche
```

![Version 1 (blue) servie sur le port 30080](docs/img/14-k8s-blue.png)

```bash
kubectl -n kanban patch service kanban-web -p '{"spec":{"selector":{"version":"green"}}}'
curl localhost:30080/api/version
# {"version":"2.0","host":"api-green-..."} — bandeau vert, recherche de cartes
```

![Version 2 (green) après la bascule du Service](docs/img/15-k8s-green.png)

Retour à la version 1 :

```bash
kubectl -n kanban patch service kanban-web -p '{"spec":{"selector":{"version":"blue"}}}'
```

### Sondes readiness et liveness

- **Readiness** (`/actuator/health`, port 8080) : le pod ne reçoit du trafic que lorsque Spring Boot et la base sont prêts. C'est elle qui rend la bascule sûre.
- **Liveness** (`/actuator/health/liveness`) : volontairement indépendante de MySQL — une panne de la base retire les API du Service (readiness) sans les faire redémarrer.
- **Web** : sondes HTTP sur `/` (port 80).

### Persistance des données

La base est stockée sur le PVC `mysql-data`. Vérification : une carte créée reste présente après suppression du pod MySQL.

```bash
kubectl -n kanban delete pod -l tier=db    # le Deployment recrée le pod, les données restent
kubectl -n kanban get pods -l tier=db      # nouveau pod, âge récent
curl localhost:30080/api/boards            # le tableau et ses cartes sont toujours là
```

![Persistance du tableau après redémarrage du pod MySQL](docs/img/16-k8s-persistence.png)

## Étape 7 : Blue-Green

*À compléter : bascule du Service, requêtes continues avec `scripts/load.sh`, rollback, captures.*

## Étape 8 : Nagios

*À compléter : supervision de la disponibilité, alertes, captures.*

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