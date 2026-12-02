# Friends server image: docker build -t achievement-tracker-server .
FROM eclipse-temurin:21-jdk AS build
WORKDIR /src
COPY app/src/main/java/app/achievementtracker/core/Json.java app/src/main/java/app/achievementtracker/core/Json.java
COPY server/app server/app
RUN javac -d /out app/src/main/java/app/achievementtracker/core/Json.java server/app/achievementtracker/server/SocialServer.java

FROM eclipse-temurin:21-jre
RUN useradd --system --uid 10001 --home /data atserver && mkdir /data && chown atserver /data
COPY --from=build /out /app
USER atserver
WORKDIR /data
VOLUME /data
EXPOSE 8787
ENTRYPOINT ["java", "-Xmx256m", "-cp", "/app", "app.achievementtracker.server.SocialServer", "8787", "/data/social-data.json"]
