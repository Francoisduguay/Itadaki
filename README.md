# Itadaki いただき

POC d'application de nutrition construite avec **Spring AI** : on photographie son assiette, un modèle
multimodal local (via **Ollama**) reconnaît le plat, liste les ingrédients et estime les glucides, protéines,
lipides et calories. L'utilisateur peut signaler une erreur pour obtenir une nouvelle analyse, corriger les
valeurs à la main, et suivre l'évolution de sa consommation.

![Itadaki : tableau de bord, analyse d'un plat et historique](docs/screenshot.png)

## Fonctionnalités

- **Analyse d'une photo** : nom du plat, ingrédients avec leur poids estimé, glucides / protéines / lipides,
  calories, niveau de confiance et un conseil nutritionnel. Une précision facultative peut guider l'IA
  (« demi-portion », « plat végétarien »…).
- **« Ce n'est pas ça »** : l'utilisateur explique l'erreur ; la photo, la réponse précédente et sa correction
  sont renvoyées au modèle pour une deuxième analyse.
- **Correction manuelle** des valeurs (les calories sont recalculées depuis les macros si on les laisse vides).
- **Historique** des repas affiché **par jour, par semaine ou par mois** sous forme de calendrier (semaine
  en 7 colonnes, mois en grille avec miniatures), avec navigation de période en période, total de calories
  par jour et moyenne de la période, et pour chaque repas la **chronologie de toutes ses analyses et
  corrections**.
- **Tableau de bord** sur 7, 14 ou 30 jours : calories du jour face à l'objectif quotidien, moyenne par jour,
  nombre de repas, répartition de l'énergie entre glucides, protéines et lipides, graphique des calories
  par jour, chaque colonne découpée en glucides, protéines et lipides (avec infobulles et vue tableau). La vue **« Aujourd'hui »** montre la journée en cours, avec
  les calories de chaque repas.
- **Objectif calorique** saisi directement, ou calculé à partir du sexe, de l'âge, de la taille, du poids et
  du niveau d'activité, avec la même méthode que le
  [calculateur de calories de calculator.net](https://www.calculator.net/calorie-calculator.html) :
  métabolisme de base (formule de Mifflin-St Jeor) multiplié par un facteur d'activité de 1,2 à 1,9 pour
  obtenir les calories de maintien, puis sept objectifs au choix, de « prendre 1 kg par semaine »
  (+1 000 kcal par jour) à « perdre 1 kg par semaine » (−1 000 kcal par jour).
  Les objectifs sous le minimum recommandé (1 500 kcal pour un homme, 1 200 kcal pour une femme) sont
  signalés, et aucune perte de poids n'est proposée quand les besoins sont déjà bas.
- **Contrôle de cohérence des calories** : si les calories annoncées par le modèle s'écartent de plus de 15 %
  de celles qu'on calcule à partir de ses propres macros (4 kcal/g de glucides et de protéines, 9 kcal/g de
  lipides — facteurs d'Atwater), elles sont recalculées et l'écart est affiché.
- **Interface en trois onglets** : « Analyser un plat », « Ma consommation » et « Historique ». L'adresse
  garde l'onglet ouvert (`#consommation`, `#historique`) ou le repas affiché (`#meal/42`).
- **API REST documentée avec Swagger**, base **H2** consultable depuis la console web.

## Stack technique

| Élément | Choix |
|---|---|
| Langage / framework | Java 21, Spring Boot 4.2 |
| IA | Spring AI 2.1 (`ChatClient`, sortie structurée), Ollama, modèle multimodal `gemma3:4b` |
| Persistance | Spring Data JPA (Hibernate 7), base H2 en fichier |
| Documentation API | springdoc-openapi 3.2 (Swagger UI) |
| Interface web | HTML / CSS / JavaScript (modules ES), servie par Spring Boot, sans build ni CDN |

## Prérequis

- **Java 21**
- **[Ollama](https://ollama.com/)** démarré sur `http://localhost:11434`
- Le modèle `gemma3:4b` (~3,3 Go). Il est téléchargé automatiquement au premier démarrage s'il manque,
  ou à l'avance avec :

  ```bash
  ollama pull gemma3:4b
  ```

Aucune carte graphique n'est nécessaire : sur un processeur, une analyse prend environ **une minute**.

## Lancer l'application

```bash
./mvnw spring-boot:run
```

Puis ouvrir :

| Adresse | Contenu |
|---|---|
| http://localhost:8080/ | Application web |
| http://localhost:8080/swagger-ui.html | Documentation interactive de l'API (Swagger UI) |
| http://localhost:8080/v3/api-docs | Spécification OpenAPI (JSON) |
| http://localhost:8080/h2-console | Console H2 — JDBC URL `jdbc:h2:file:./data/itadaki;AUTO_SERVER=TRUE`, utilisateur `sa`, sans mot de passe |

Les données sont conservées dans `data/` (ignoré par Git) : supprimer ce dossier repart d'une base vide.

### Mode démo

```bash
./mvnw spring-boot:run -Dspring-boot.run.profiles=demo
```

Le profil `demo` utilise sa propre base (`data/itadaki-demo`) et la remplit, si elle est vide, avec une
dizaine de repas répartis sur la dernière semaine (dont une deuxième analyse demandée par l'utilisateur et
une correction manuelle). Ces analyses ont été produites par le vrai pipeline (`gemma3:4b` + contrôle des
calories) sur les photos de `src/main/resources/demo/photos`, puis enregistrées dans
`src/main/resources/demo/meals.json` : le démarrage est instantané et les dates sont calculées par rapport
au jour courant. On peut ensuite analyser de nouvelles photos normalement.

## API REST

| Méthode | Chemin | Rôle |
|---|---|---|
| `POST` | `/api/meals` | Téléverser une photo (`multipart` : `image`, `hint` facultatif) et l'analyser |
| `GET` | `/api/meals?from&to&page&size` | Historique des repas, du plus récent au plus ancien |
| `GET` | `/api/meals/{id}` | Un repas avec toutes ses analyses et corrections |
| `GET` | `/api/meals/{id}/image` | La photo |
| `POST` | `/api/meals/{id}/reanalyze` | Signaler une erreur (`{"hint": "..."}`) et relancer l'analyse |
| `PUT` | `/api/meals/{id}` | Corriger les valeurs à la main |
| `DELETE` | `/api/meals/{id}` | Supprimer un repas, sa photo et ses analyses |
| `GET` | `/api/stats/daily?from&to` | Calories et macros jour par jour (14 derniers jours par défaut) |
| `GET` | `/api/stats/summary` | Aujourd'hui face à l'objectif, moyenne et répartition sur 7 jours |
| `GET` | `/api/goal` | L'objectif calorique quotidien et, s'il a été calculé, le profil et l'objectif choisis |
| `PUT` | `/api/goal` | Saisir l'objectif à la main (`{"dailyCalories": 1800}`) |
| `POST` | `/api/goal/estimate` | Calculer les besoins d'un profil et les objectifs possibles, sans rien enregistrer |
| `PUT` | `/api/goal/plan` | Choisir un objectif (`{"profile": {...}, "plan": "LOSS"}`) ; les calories sont calculées par le serveur |

Exemple :

```bash
curl -F image=@assiette.jpg -F "hint=demi-portion" http://localhost:8080/api/meals
```

Les erreurs suivent le format *Problem Details* (RFC 9457) : `400` fichier ou requête invalide (avec les
champs en erreur), `404` repas inconnu, `413` photo trop lourde (10 Mo max), `422` aucun aliment sur la photo,
`502` échec du modèle, `504` délai dépassé.

## Architecture

```mermaid
flowchart LR
    UI["Page web<br/>(static/)"] -->|REST / JSON| C["MealController<br/>StatsController<br/>GoalController"]
    SW["Swagger UI"] --> C
    C --> S["MealService<br/>StatsService<br/>GoalService"]
    S --> V["FoodVisionService<br/>(ChatClient Spring AI)"]
    V -->|"photo + prompt<br/>+ schéma JSON"| O["Ollama<br/>gemma3:4b"]
    S --> R["MealRepository<br/>CalorieGoalRepository<br/>(Spring Data JPA)"]
    R --> DB[("H2<br/>data/itadaki")]
```

```
src/main/java/fr/epita/absolutecinema/itadaki
├── ai/          FoodVisionService (appel du modèle), NutritionEstimate (réponse structurée), NutritionMath
├── config/      OpenAPI, Clock
├── demo/        DemoDataLoader (profil demo)
├── domain/      Meal, MealImage, MealAnalysis, IngredientPortion, CalorieGoal, BodyProfile
├── repository/  MealRepository, CalorieGoalRepository
├── service/     MealService, StatsService, GoalService, CalorieCalculator
└── web/         MealController, StatsController, GoalController, GlobalExceptionHandler, dto/
src/main/resources
├── application.properties, application-demo.properties
├── demo/        photos et analyses du mode démo
└── static/      interface web (index.html, css/, js/)
```

### Comment se passe une analyse

1. `MealService` vérifie le fichier (JPEG, PNG ou WebP, reconnu à ses premiers octets et non à l'extension).
2. `FoodVisionService` envoie la photo au modèle avec un *prompt système* de nutritionniste. Grâce à la
   **sortie structurée native** de Spring AI (`AdvisorParams.ENABLE_NATIVE_STRUCTURED_OUTPUT`), le schéma JSON
   du record `NutritionEstimate` est transmis à Ollama, qui contraint la réponse du modèle à ce format ;
   Spring AI la convertit ensuite en objet Java. Une réponse inexploitable déclenche une nouvelle tentative.
3. Les calories sont contrôlées par rapport aux macros (voir plus haut), puis le repas et son analyse sont
   enregistrés.
4. Pour une **nouvelle analyse**, le prompt contient la réponse précédente et la correction de l'utilisateur,
   en précisant que cette correction prime sur ce que le modèle croit voir.

L'appel au modèle peut durer une minute : il est fait **en dehors de toute transaction** pour ne pas bloquer
de connexion à la base.

### Modèle de données

- **`Meal`** : un repas photographié et ses valeurs actuelles (celles de sa dernière analyse), qui sont
  celles comptées dans les statistiques.
- **`MealImage`** : les octets de la photo, dans une table séparée pour que la liste de l'historique ne
  charge jamais les images.
- **`MealAnalysis`** : chaque analyse de l'IA et chaque correction manuelle est conservée (source, plat,
  ingrédients, macros, calories annoncées par le modèle, confiance, conseil, indication de l'utilisateur).
- **`CalorieGoal`** : l'objectif calorique quotidien (une seule ligne, l'application n'ayant pas de comptes),
  sa source (saisi ou calculé), l'objectif choisi et le dernier profil (`BodyProfile`) donné au calcul.

### Diagrammes UML

Les diagrammes sont dans [`docs/uml/`](docs/uml) : chaque source PlantUML (`.puml`) est à côté de son image.

| Diagramme | Ce qu'il montre |
|---|---|
| [Cas d'utilisation](docs/uml/use-cases.png) | Ce que font l'utilisateur et le développeur, et où intervient le modèle |
| [Architecture](docs/uml/architecture.png) | Les composants de l'application, Ollama et la base H2 |
| [Déploiement](docs/uml/deployment.png) | Ce qui tourne sur le poste : JVM, Ollama, fichiers H2 |
| [Classes du back-end](docs/uml/backend-classes.png) | Contrôleurs, services, IA et dépôts, avec leurs dépendances |
| [Modèle du domaine](docs/uml/domain-model.png) | Entités JPA, valeurs intégrées et énumérations |
| [Base de données](docs/uml/database.png) | Tables, colonnes, clés et index de la base H2 |
| [Analyse d'une photo](docs/uml/sequence-analyse.png) | Séquence de `POST /api/meals`, erreurs et transaction comprises |
| [Correction d'une analyse](docs/uml/sequence-correction.png) | Nouvelle analyse avec une indication, ou saisie manuelle |
| [Objectif calorique](docs/uml/sequence-goal.png) | Calcul et enregistrement de l'objectif, puis mise à jour du tableau de bord |
| [Calcul des besoins](docs/uml/activity-goal.png) | Règles du calcul : BMR, maintien, plans, minimum recommandé |
| [Modules de l'interface](docs/uml/frontend-modules.png) | Modules JavaScript, leurs imports et leurs événements |

Pour régénérer les images après une modification, avec [PlantUML](https://plantuml.com) 1.2026.10
(sa mise en page intégrée évite d'installer Graphviz) :

```bash
java -DPLANTUML_LIMIT_SIZE=8192 -jar plantuml-1.2026.10.jar -tpng -charset UTF-8 docs/uml/*.puml
```

## Configuration

Principales propriétés de `src/main/resources/application.properties` :

| Propriété | Valeur | Rôle |
|---|---|---|
| `spring.ai.ollama.chat.model` | `gemma3:4b` | Modèle multimodal utilisé |
| `spring.ai.ollama.chat.temperature` | `0.2` | Réponses plus stables |
| `spring.ai.ollama.chat.keep-alive` | `60m` | Garde le modèle en mémoire entre deux analyses |
| `spring.ai.ollama.init.pull-model-strategy` | `when_missing` | Télécharge le modèle au démarrage s'il manque |
| `spring.http.clients.read-timeout` | `5m` | Laisse le temps au modèle de répondre sur CPU |
| `itadaki.daily-calorie-goal` | `2000` | Objectif calorique quotidien (kcal) tant qu'aucun n'a été choisi dans l'application |
| `itadaki.analysis-language` | `French` | Langue du nom du plat, des ingrédients et des conseils |

**Changer de modèle** : tout modèle Ollama capable de lire des images convient, par exemple
`qwen2.5vl:7b` (plus précis, plus lent) ou `llama3.2-vision`. Il suffit de modifier
`spring.ai.ollama.chat.model`.

**Passer à une API d'IA** : remplacer la dépendance `spring-ai-starter-model-ollama` par le starter du
fournisseur (par exemple `spring-ai-starter-model-openai`) et configurer sa clé. Le code passe par
l'abstraction `ChatClient` de Spring AI et n'a pas besoin de changer.

## Limites du POC

- Les estimations d'un petit modèle local sont **indicatives** : portions et calories peuvent être
  approximatives, et certains ingrédients ressortent parfois en anglais.
- Sur processeur, une analyse prend environ une minute ; une carte graphique ou une API d'IA la rendrait
  quasi instantanée.
- Application mono-utilisateur, sans authentification.

## Crédits

- **Photos de démonstration** : issues de Wikimedia Commons, redimensionnées ; voir
  [`src/main/resources/demo/photos/CREDITS.md`](src/main/resources/demo/photos/CREDITS.md).
- **Polices** : [Shippori Mincho B1](https://github.com/fontdasu/ShipporiMincho) et
  [Zen Kaku Gothic New](https://github.com/googlefonts/zen-kakugothic), sous licence SIL Open Font License 1.1,
  embarquées dans `src/main/resources/static/fonts/` (sous-ensembles latins) pour fonctionner hors ligne.
