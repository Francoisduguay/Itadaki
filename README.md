# Itadaki いただき

POC d'application de nutrition construite avec **Spring AI** : on photographie son assiette, un modèle
multimodal local (via **Ollama**) reconnaît le plat, liste les ingrédients et estime les glucides, protéines,
lipides et calories. L'utilisateur peut signaler une erreur pour obtenir une nouvelle analyse, corriger les
valeurs à la main, et suivre l'évolution de sa consommation.

![Analyse d'un plat : nom, calories, répartition des macros, ingrédients estimés et conseil](docs/screenshots/analyser.png)

| Ma consommation | Historique et analyses d'un repas |
|---|---|
| ![Tableau de bord : calories du jour face à l'objectif, moyenne, répartition des macros et graphique par jour](docs/screenshots/consommation.png) | ![Un repas corrigé par l'utilisateur (tajine devenu couscous) avec la chronologie de ses analyses, au-dessus du calendrier de la semaine](docs/screenshots/historique.png) |

## Vision

Suivre son alimentation est fastidieux : il faut peser, chercher chaque aliment dans une base, saisir les
quantités, et la plupart des gens abandonnent au bout de quelques jours. Itadaki part d'un geste qu'on fait
déjà, photographier son assiette, et laisse l'IA faire la saisie.

- **Pour qui** : quelqu'un qui veut mieux manger, perdre ou prendre du poids, sans devenir expert en nutrition
  ni passer cinq minutes à chaque repas.
- **Ce qu'on vise** : aller de « compter » à « comprendre », puis à « changer ses habitudes ». La photo donne
  une estimation en un geste ; le tableau de bord et l'historique montrent les tendances (une semaine trop
  riche en lipides, des journées loin de l'objectif) ; les conseils aident à corriger le tir.
- **La correction au centre** : une estimation à partir d'une photo reste approximative (portion cachée,
  sauce, huile de cuisson). Plutôt que de prétendre à une précision qu'elle n'a pas, l'application rend
  l'erreur facile à signaler : on explique en une phrase ce qui ne va pas et l'IA recommence en tenant compte
  de la remarque. Chaque analyse reste visible, et l'utilisateur garde le dernier mot.
- **Local d'abord** : le modèle tourne sur la machine avec Ollama, les photos de repas ne quittent pas
  l'ordinateur.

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

Aucune carte graphique n'est nécessaire : sur un processeur, une analyse prend **une à deux minutes**.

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
`src/main/resources/demo/meals.json` : le démarrage est instantané et les repas sont datés par rapport au
jour où la base est remplie. Pour repartir d'aujourd'hui (avant une démo, par exemple), arrêter l'application
et supprimer `data/itadaki-demo.*`. On peut ensuite analyser de nouvelles photos normalement.

### Tests

```bash
./mvnw test
```

Les tests utilisent une base H2 en mémoire et ne contactent pas Ollama : ils passent sans le modèle.

| Test | Ce qu'il vérifie |
|---|---|
| `ItadakiApplicationTests` | le contexte Spring démarre (configuration, entités, contrôleurs) |
| `CalorieCalculatorTest` | la formule de Mifflin-St Jeor (comparée à calculator.net), le minimum de calories selon le sexe, l'absence de plan de perte de poids quand le besoin est trop bas |
| `GoalControllerTest` | l'API `/api/goal` : objectif par défaut, objectif manuel repris par les statistiques, valeurs hors limites refusées, plans proposés, plan choisi enregistré avec le profil, profils invalides refusés (MockMvc) |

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
├── service/     MealService, StatsService, GoalService, CalorieCalculator,
│                dto/ (objets échangés avec l'API : requêtes et réponses)
└── web/         MealController, StatsController, GoalController, GlobalExceptionHandler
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

L'appel au modèle peut durer une à deux minutes : il est fait **en dehors de toute transaction** pour ne pas bloquer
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

### Vues ArchiMate

Quatre vues [ArchiMate](https://www.opengroup.org/archimate-forum/archimate-overview) sont dans
[`docs/archimate/`](docs/archimate), chacune en source PlantUML (`.puml`) et en image :

| Vue | Ce qu'elle montre |
|---|---|
| [Vue en couches](docs/archimate/layers.png) | Ce que fait l'utilisateur, les services de l'application qui l'y aident et les logiciels sur lesquels ils tournent |
| [Architecture en couches du code](docs/archimate/code-layers.png) | Les couches du dépôt, de la page web aux entités, avec le package Java de chacune |
| [Application et données](docs/archimate/application.png) | Les composants (interface web, serveur, modèle d'IA), l'API REST et les données enregistrées |
| [Processus d'analyse](docs/archimate/meal-process.png) | D'une photo au repas compté dans la consommation, avec la correction par l'IA ou à la main |

Pour régénérer les images après une modification, avec [PlantUML](https://plantuml.com) 1.2026.10 :

```bash
java -DPLANTUML_LIMIT_SIZE=8192 -jar plantuml-1.2026.10.jar -tpng -charset UTF-8 docs/archimate/*.puml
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
- Sur processeur, une analyse prend une à deux minutes ; une carte graphique ou une API d'IA la rendrait
  quasi instantanée.
- Application mono-utilisateur, sans authentification.

## Feuille de route

Ce que le POC deviendrait pour une première version :

| Étape | Contenu |
|---|---|
| Fiabiliser l'estimation | Ancrer les macros dans une base nutritionnelle (table [Ciqual](https://ciqual.anses.fr/) de l'Anses, Open Food Facts) grâce au *tool calling* de Spring AI : le modèle reconnaît les ingrédients et leur poids, la base donne les valeurs. Mesurer la précision sur un jeu de photos étiquetées et comparer les modèles (`gemma3:4b`, `qwen2.5vl:7b`, API distante). |
| Aider à changer d'habitudes | Repères de répartition des macros avec une alerte quand on s'en écarte, bilan de la semaine rédigé par l'IA à partir de l'historique, objectifs au-delà des calories (fibres, sucres, protéines), suivi des jours passés dans l'objectif. |
| Passer à plusieurs utilisateurs | Comptes et authentification (Spring Security), un objectif et un historique par personne, photos dans un stockage objet plutôt qu'en base. |
| Rendre l'analyse fluide | Analyse asynchrone avec suivi de l'avancement (la requête n'attend plus une minute), carte graphique ou API d'IA pour répondre en quelques secondes, application mobile pour photographier à table. |

## Équipe

Projet du cours Spring AI (EPITA, décembre 2026), équipe **absolutecinema** :

- Francois Duguay ([Francoisduguay](https://github.com/Francoisduguay))
- Jesy Estone Crouvisier ([Jesy1711](https://github.com/Jesy1711))

## Crédits

- **Photos de démonstration** : issues de Wikimedia Commons, redimensionnées ; voir
  [`src/main/resources/demo/photos/CREDITS.md`](src/main/resources/demo/photos/CREDITS.md).
- **Polices** : [Shippori Mincho B1](https://github.com/fontdasu/ShipporiMincho) et
  [Zen Kaku Gothic New](https://github.com/googlefonts/zen-kakugothic), sous licence SIL Open Font License 1.1,
  embarquées dans `src/main/resources/static/fonts/` (sous-ensembles latins) pour fonctionner hors ligne.
