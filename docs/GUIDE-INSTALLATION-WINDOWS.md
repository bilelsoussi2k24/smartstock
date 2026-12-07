# Guide d'installation — Windows 11

## 1. Prerequis

| Outil | Version | Verification |
|---|---|---|
| JDK | 17 ou plus | `java -version` |
| MySQL Server | 8.0 | service MySQL demarre |
| Maven | fourni (`mvnw.cmd`) | aucune installation globale necessaire |

Si `java -version` n'affiche pas la version 17, installer un JDK 17 (Temurin, Oracle ou Microsoft
OpenJDK) et verifier que `JAVA_HOME` pointe vers son dossier.

## 2. Creer la base et l'utilisateur applicatif

Ouvrir un terminal **invite de commandes** a la racine du projet :

```bat
mysql -u root -p < database\setup_mysql.sql
```

Le script :

1. cree la base `smartstock_db` (utf8mb4) ;
2. cree l'utilisateur `smartstock` avec le mot de passe `smartstock` ;
3. lui donne les droits sur cette seule base.

Verification :

```bat
mysql -u smartstock -p smartstock_db -e "SHOW TABLES;"
```

La base peut etre vide : Flyway cree le schema au premier demarrage.

## 3. Configurer la connexion (si necessaire)

Fichier `src/main/resources/application.properties` :

```properties
spring.datasource.url=jdbc:mysql://localhost:3306/smartstock_db?createDatabaseIfNotExist=true&useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Europe/Paris&characterEncoding=UTF-8
spring.datasource.username=smartstock
spring.datasource.password=smartstock
```

Adapter le port, l'utilisateur ou le mot de passe si votre installation differe.

## 4. Lancer l'application

```bat
mvnw.cmd spring-boot:run
```

ou avec le jar :

```bat
mvnw.cmd package
java -jar target\smartstock.jar
```

Attendre la ligne `Started SmartStockApplication`, puis ouvrir
**http://localhost:8080**.

Au premier demarrage :

- Flyway applique les migrations (`flyway_schema_history`) ;
- `DataInitializer` cree les comptes, 6 categories, 12 produits et 7 ventes de demonstration
  **uniquement si la base est vide**.

## 5. Comptes de demonstration

| Identifiant | Mot de passe | Role |
|---|---|---|
| admin | admin123 | ADMIN |
| employe | employe123 | EMPLOYEE |

## 6. Executer les tests

```bat
mvnw.cmd test
```

Les tests utilisent H2 en memoire (mode MySQL) : aucune base MySQL n'est modifiee.

## 7. Depannage

| Symptome | Cause probable | Solution |
|---|---|---|
| `Access denied for user 'smartstock'` | script SQL non execute ou mot de passe different | relancer `database/setup_mysql.sql`, verifier `application.properties` |
| `Communications link failure` | service MySQL arrete | demarrer le service MySQL (services Windows) |
| `Port 8080 was already in use` | autre instance | fermer l'ancienne application ou changer `server.port` |
| Page blanche / 500 au demarrage | migration en echec | lire le log : la migration fautive est nommee, restaurer la sauvegarde si besoin |
| `Table 'smartstock_db.users' doesn't exist` | Flyway desactive | verifier `spring.flyway.enabled=true` |

## 8. Sauvegarde / restauration MySQL

```bat
mysqldump -u root -p smartstock_db > sauvegarde.sql
mysql -u root -p smartstock_db < sauvegarde.sql
```

Toujours sauvegarder avant une mise a jour du schema.
