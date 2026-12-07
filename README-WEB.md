# SmartStock 360 — guide web

Ce fichier est conservé pour les liens existants. La documentation à jour se trouve dans :

- **[README.md](README.md)** — présentation, fonctionnalités, démarrage, tests, structure.
- **[docs/GUIDE-INSTALLATION-WINDOWS.md](docs/GUIDE-INSTALLATION-WINDOWS.md)** — installation MySQL/JDK.
- **[docs/ARCHITECTURE.md](docs/ARCHITECTURE.md)** — architecture et diagrammes UML.
- **[docs/CHALLENGE-JAVA-2026.md](docs/CHALLENGE-JAVA-2026.md)** — dossier pédagogique.
- **[docs/DEMO-10-ETAPES.md](docs/DEMO-10-ETAPES.md)** — scénario de soutenance.

## Rappel express

```bat
mysql -u root -p < database\setup_mysql.sql
mvnw.cmd spring-boot:run
```

Application : http://localhost:8080 — comptes de démonstration `admin / admin123` et
`employe / employe123` (créés uniquement si la base est vide).

Le schéma est géré par **Flyway** (`src/main/resources/db/migration`, 5 migrations) ;
`spring.jpa.hibernate.ddl-auto=none` évite toute modification implicite par Hibernate.
