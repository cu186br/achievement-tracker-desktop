# Friends server

One small Java program that runs the Friends and Chat pages: accounts with friend codes, friend links, shared profiles, direct messages and parties. One file, no libraries, needs a JDK 17 or newer.

```
sh server/run.sh 8787 social-data.json
```

On plain Windows (no Git Bash/WSL), from the repo folder:

```
javac -d out app\src\main\java\app\achievementtracker\core\Json.java server\app\achievementtracker\server\*.java
java -cp out app.achievementtracker.server.SocialServer 8787 social-data.json
```

Then, in the app, open **Friends**, enter the server address (for example `http://my-server:8787`), your name, and press **Create my account**. Everyone uses the same address, then swaps friend codes.

- **What it stores**: a name, a friend code, a hashed secret, friend links, the profile each person chose to publish, parties, and a short inbox of messages and invites for each person (the last 400 events, 14 days). No emails, no passwords, no Steam keys. Messages to someone who is offline wait in their inbox.
- **Who sees what**: only accepted friends can view a profile, and only the parts that person ticked under "Share with friends". Only friends can message or invite each other.
- **Safety**: requests are rate limited per address and profiles are capped at 100 KB. The server speaks plain HTTP. On the internet, put it behind a reverse proxy that adds HTTPS (Caddy: `reverse_proxy localhost:8787`) and open only that port.
- **Backups**: everything is in the one data file; copy it while the server runs.
- **Check it works**: `sh desktop/test.sh` starts it and runs people through every feature.

## Docker and Cloudflare Tunnel

The repo root has a `Dockerfile` and a `docker-compose.yml` that run the server and a Cloudflare Tunnel together. No port is opened on the host.

1. In Cloudflare (Zero Trust > Networks > Tunnels) create a tunnel, choose **Docker**, and copy the token. Add a public hostname such as `friends.yourdomain.com` with service `HTTP` and URL `localhost:8787`.
2. On the server, in the repo folder, create a file named `.env` containing `TUNNEL_TOKEN=` followed by the token.
3. Run `docker compose up -d --build`.
4. For **voice chat**, add a second public hostname entry to the same tunnel: the same hostname (`friends.yourdomain.com`), Path `voice`, service `HTTP`, URL `localhost:8788`. Put it **above** the entry without a path (drag to reorder), so `/voice` goes to the voice port and everything else to 8787.
5. In the app, open Friends and use `https://friends.yourdomain.com` as the server address.

The data file is kept in the `data` folder next to `docker-compose.yml`, so it survives rebuilds. Back that folder up. Update with `git pull` and `docker compose up -d --build`. Logs: `docker compose logs -f`.
