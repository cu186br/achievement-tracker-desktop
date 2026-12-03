# Running the friends server

The friends server is one small Java file with no libraries. It runs the Friends, Chat and Parties features. It needs a JDK 17 or newer.

## What it stores

A name, a friend code, the Steam ID the account is tied to, a hashed secret for each signed-in computer (up to 6), friend links, the profile each person chose to publish, parties, and a short inbox of messages and invites per person (the last 400 events, 14 days). No emails, no passwords, no Steam keys. Everything is in one data file.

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

## Sign in with Steam

The server verifies Steam sign-ins itself (Steam OpenID), so it needs to reach `https://steamcommunity.com` (outbound HTTPS). Docker and the plain setups already can. It learns only the public 17-digit Steam ID. The account is stored against it, so signing in again from any computer returns the same account.

For the sign-in the browser is sent back to the server's own address, so the address people type in the program must work in a browser too (it does for a tunnel, a LAN address or `localhost`). Behind a proxy or tunnel pass the usual `Host` and `X-Forwarded-Proto` headers (Cloudflare Tunnel and Caddy do). Old programs that cannot sign in with Steam can still create an account without it.

After updating the server, rebuild it: `docker compose up -d --build`.

## Backups

Copy the data file while the server runs. It now also holds each account's Steam ID, so a restored file keeps everyone's accounts.

## Checking it works

`sh desktop/test.sh` starts a server and runs people through every feature.

See also `server/README.md`.
