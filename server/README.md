# Friends server

One small Java program that runs the Friends and Chat pages: accounts with friend codes, friend links, shared profiles, direct messages and parties. One file, no libraries, needs a JDK 17 or newer.

```
sh server/run.sh 8787 social-data.json
```

On plain Windows (no Git Bash/WSL), from the repo folder:

```
javac -d out app\src\main\java\app\achievementtracker\core\Json.java server\app\achievementtracker\server\SocialServer.java
java -cp out app.achievementtracker.server.SocialServer 8787 social-data.json
```

Then, in the app, open **Friends**, enter the server address (for example `http://my-server:8787`), your name, and press **Create my account**. Everyone uses the same address, then swaps friend codes.

- **What it stores**: a name, a friend code, a hashed secret, friend links, the profile each person chose to publish, parties, and a short inbox of messages and invites for each person (the last 400 events, 14 days). No emails, no passwords, no Steam keys. Messages to someone who is offline wait in their inbox.
- **Who sees what**: only accepted friends can view a profile, and only the parts that person ticked under "Share with friends". Only friends can message or invite each other.
- **Safety**: requests are rate limited per address and profiles are capped at 100 KB. The server speaks plain HTTP. On the internet, put it behind a reverse proxy that adds HTTPS (Caddy: `reverse_proxy localhost:8787`) and open only that port.
- **Backups**: everything is in the one data file; copy it while the server runs.
- **Check it works**: `sh desktop/test.sh` starts it and runs people through every feature.
