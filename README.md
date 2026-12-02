# Multi-Agent Travel Planning System (JADE)

A Java + JADE multi-agent system that searches for transport and accommodation options
matching a traveller's constraints (budget, duration, rating, distance from the centre)
and returns a sorted list of recommendations.

## Setup

Requirements: JDK 17 or newer, Maven and Git.

### Install the JADE JAR locally

Install JADE 4.6.1 locally once before building:

```powershell
git clone https://github.com/dpsframework/jade-platform.git
cd jade-platform
mvn clean package
mvn install:install-file "-Dfile=target\jade-platform-4.6.1.jar" "-DgroupId=com.tilab.jade" "-DartifactId=jade" "-Dversion=4.6.1" "-Dpackaging=jar"
```

### Build

From the root of this project:

```powershell
mvn compile
```

## Running

Run `org.example.Main` from your IDE.

This opens the JADE GUI and starts `trainAgent`, `airAgent`, `westHotelsAgent`, `eastHotelsAgent`,
`plannerAgent`, `userAgent` and `csvTester`. Results are printed to the console.

- To try a different trip, edit the `TravelRequest` in `UserAgent.java`.
- To change how many CSV requests are tested (default 5, maximum 500), edit the `csvTester` argument in `Main.java`.


