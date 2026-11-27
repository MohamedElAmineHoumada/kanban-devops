# Kanban : tableau de bord de suivi de projets (Groupe 6, DevOps II)

Application web Kanban : tableaux, colonnes, cartes déplaçables (glisser-déposer), historique des actions, export CSV/JSON.

**Stack :** React (Vite) · Spring Boot 3 (Java 17) · MySQL 8 · Docker · (Jenkins, Kubernetes, Nagios à venir)

## Structure
```
backend/      API REST Spring Boot (+ tests MockMvc/H2)
frontend/     Interface React servie par nginx (nginx relaie /api vers l'API)
k8s/          manifests Kubernetes (Jours 4-5)
monitoring/   configuration Nagios (Jour 6)
scripts/      healthcheck.sh (codes Nagios), load.sh (génère du trafic)
```

## Lancer avec Docker (recommandé)
```bash
cp .env.example .env          # puis modifier le mot de passe
docker compose up -d --build
```
Ouvrir http://localhost:8080. Vérifier : `curl localhost:8080/api/version`.

## Deux versions en même temps (préparation Blue-Green)
```bash
WEB_PORT=8081 APP_VERSION=1.0 docker compose -p kanban-v1 up -d --build
WEB_PORT=8082 APP_VERSION=2.0 docker compose -p kanban-v2 up -d --build
```
Le bandeau est **bleu pour la v1** et **vert pour la v2** : on voit la bascule en direct.

## Lancer sans Docker (développement)
```bash
docker run -d --name mysql-dev -p 3306:3306 -e MYSQL_ROOT_PASSWORD=root -e MYSQL_DATABASE=kanban mysql:8
cd backend && mvn spring-boot:run          # API sur :8080
cd frontend && npm install && npm run dev  # interface sur :5173
```
Tests du backend : `cd backend && mvn test` (base H2 en mémoire, MySQL non requis).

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
