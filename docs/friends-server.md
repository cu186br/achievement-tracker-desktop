# Running the friends server

The friends server is one small Java file with no libraries. It runs the Friends, Chat and Parties features. It needs a JDK 17 or newer.

## What it stores

A name, a friend code, a hashed secret, friend links, the profile each person chose to publish, parties, and a short inbox of messages and invites per person (the last 400 events, 14 days). No emails, no passwords, no Steam keys. Everything is in one data file.

## Option 1: plain Java (any system)

```
sh server/run.sh 8787 social-data.json
```

On plain Windows (no Git Bash or WSL), from the repo folder:

```
javac -d out app\src\main\java\app\achievementtracker\core\Json.java server\app\achievementtracker\server\*.java
java -cp out app.achievementtracker.server.SocialServer 8787 social-data.json
```

## Option 2: Windows, double-click

Run `start-server.bat`. It builds the server the first time, prints the addresses to use (same PC, home network) and starts it on port 8787. Friends elsewhere need port 8787 forwarded on your router, or a private network such as Tailscale.

## Option 3: Docker with a Cloudflare Tunnel (recommended for the internet)

`docker-compose.yml` runs the server and a Cloudflare Tunnel together. No port is opened on your network.

1. In Cloudflare Zero Trust, create a tunnel and copy its token. Add a public hostname that points to `http://localhost:8787`.
2. Next to `docker-compose.yml` make a file named `.env` containing `TUNNEL_TOKEN=your-token`.
3. Run `docker compose up -d --build`.
4. The data file lives in `./data`. Back that folder up.

The tunnel container shares the server's network so the server sees each visitor's real address, which its rate limits need.

## Using it from the app

In the program open **Social > Friends**, enter the address (for example `https://friends.example.com`), your name, and press **Create my account**.

## Safety

- Requests are rate limited per address and profiles are capped at 100 KB.
- Only accepted friends can view a profile, and only the parts a person ticked. Only friends can message or invite each other.
- The server speaks plain HTTP. On the internet put it behind HTTPS: a Cloudflare Tunnel (above) or a reverse proxy such as Caddy (`reverse_proxy localhost:8787`), and open only that port.

## Backups

Copy the data file while the server runs.

## Checking it works

`sh desktop/test.sh` starts a server and runs people through every feature.

See also `server/README.md`.
