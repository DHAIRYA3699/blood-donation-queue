# Blood Donation Eligibility Queue (JAVA-P067)

Console app. Java 17, JDBC (SQLite), Queue, HashMap, custom exceptions, lambdas, Streams.
**Administrative pre-check only; it does not replace medical screening.**

## Run
    mvn package
    java -jar target/blood-donation-queue-1.0.jar            # data saved in blood_donation.db
    java -jar target/blood-donation-queue-1.0.jar --memory   # temporary data, no DB

## Tests (no extra libraries)
    mvn compile test-compile
    java -cp target/classes:target/test-classes bloodqueue.SelfTest

## Requirement map
1. Register donors (ID, blood group, age, last donation) -> `DonorService.register`
2. Predefined rules (min age 18, 90-day gap, max age 65) -> `ScreeningRules` (list of lambda `Rule`s)
3. Eligible / Deferred / Requiring Review                 -> `ScreeningRules.evaluate`, `resolveReview`
4. Tokens + waiting queue (`ArrayDeque`, FIFO)            -> `issueToken`, `callNext`, `waitingList`
5. Reports: daily screening list, blood-group counts, deferred, completed -> `dailyScreeningList`, `donorGroupCounts`, `deferredApplications`, `completedDonations`

Status flow: register -> (Eligible | Deferred | Requiring Review) -> token -> In Queue -> At Screening Counter -> Donation Completed or Deferred.
Rules: missing age/blood group or a future last-donation date -> Requiring Review; under 18 or donated < 90 days ago -> Deferred (with eligible-again date); over 65 -> Requiring Review.
