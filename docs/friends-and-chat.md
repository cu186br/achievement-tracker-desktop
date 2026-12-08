# Friends, chat and parties

The **Social** page needs a **friends server**: a small Java program that you or a friend runs. The program does not connect to any server of ours. How to run one is in [Running the friends server](friends-server.md).

## Join

1. Open **Social > Friends**.
2. Type the **server address** you were given by whoever runs your friends server (for example `https://friends.example.com` or `http://192.168.1.20:8787`), and your name. The program has no built-in server, so the address always has to come from them. Once you are connected the address is hidden on this page; **Show the friends server address** in Settings > About and help shows it again.
3. Press **Sign in with Steam**. Your browser opens Steam's own sign-in page; when you are done, go back to the program. You get an **8-character friend code**.

Everyone on the same server uses the same address, then swaps friend codes. There are no passwords to remember, and no Steam key or other private data leaves your computer.

### Your account is kept by the server

The server keeps your account (name, friend code, friends, chats waiting for you) tied to your **Steam ID**. If you delete the program's data, reinstall, or move to a new computer, press **Sign in with Steam** again and you get the **same account, friend code and friends** back. Nothing is ever reset. You can be signed in on up to 6 computers at once.

Steam does the checking in your browser (it is Steam's normal "Sign in through Steam" page, the same one many websites use). The program and the server never see your Steam password; the server only learns your public Steam ID.

- **Already have an account from before?** Open Social > Friends and press **Link to Steam**. Your friend code and friends stay exactly as they are.
- **Create without Steam** still exists, but that account lives only on your computer and cannot be got back if its data is lost.
- If the browser cannot be opened, the sign-in address is copied so you can paste it into one yourself. Finishing the sign-in has five minutes.

## Friends

- **Add a friend** with their code. When they accept, you can **View** their overview, badges, goals and showcase, or **Compare** stats side by side (the higher number lights up).
- You can see who is **online**.
- **Share with friends:** choose which of four parts you publish (overview, badges, goals, showcase). It is sent after each update and whenever you change it.

## Chat

A conversation with each friend, with unread counts. Messages to someone who is offline wait on the server until they connect. Messages are up to 500 characters and are saved on your computer too.

## Parties

- **Create a party**, invite friends from its header, and chat together.
- Any member can invite friends. You can be in one party at a time.
- **Leave**, or as host **End party** (which ends it for everyone). Join and leave notices appear in the chat.

## Notifications

New messages and invites show in the bottom bar, and as a desktop notice when you are not on the Chat page. Choose which in Settings > Sound and notifications > Social.

## Privacy

Only accepted friends can see your shared profile, and only the parts you ticked. Only friends can message or invite each other. The server stores names, friend codes, hashed secrets, friend links, the profile each person chose to publish, parties and a short inbox. See [data and privacy](data-and-privacy.md).
