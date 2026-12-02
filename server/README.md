# Friends server

A tiny server for the Friends page. One Java file, no libraries, needs a JDK 17 or newer.

```
sh server/run.sh 8787 social-data.json
```

Then, in the app, open **Friends**, type the server address (for example `http://my-pc:8787`), your name, and press **Create my account**. Each player gets an 8 character friend code. Share the code, the other person sends a request, you accept, and you can view and compare each other.

- **What it stores**: a name, a friend code, a hashed secret, the friend links, and the profile each person chose to publish (overview, badges, goals, showcase). No emails, no passwords, no Steam keys.
- **Who sees what**: only accepted friends can view a profile, and only the parts that person ticked under "Share with friends".
- **Safety**: requests are rate limited per address, profiles are capped at 100 KB. The server speaks plain HTTP. If it is on the internet, put it behind a reverse proxy that adds HTTPS (Caddy: `reverse_proxy localhost:8787`), and open only that port.
- **Backups**: everything is in the one data file; copy it to back up.
- **Check it works**: `sh server/test.sh`.
