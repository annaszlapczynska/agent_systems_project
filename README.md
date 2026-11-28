# Multi-Agent Travel Planning System (JADE)

A Java + JADE multi-agent system that searches for transport and accommodation options, 
enforces budget and duration constraints, ranks plans, and negotiates prices.

## Setup (Local JADE JAR)

Install JADE 4.6.1 locally once before building:

```powershell
git clone https://github.com/dpsframework/jade-platform.git
cd jade-platform
mvn clean package
mvn install:install-file "-Dfile=target\jade-platform-4.6.1.jar" "-DgroupId=com.tilab.jade" "-DartifactId=jade" "-Dversion=4.6.1" "-Dpackaging=jar"
```