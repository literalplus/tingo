# Tingo

__Tingo__ is a web application built to manage teacher bingos. It uses technologies like AngularJS, lesscss and
the Spring Framework. Also check out [sic](https://github.com/literalplus/sic), which is a citation management software.

## What is it?

Specifically, _Tingo_ allows anyone knowing a secret code to register, view and manage bingo fields. 
Teachers do currently have to be created by an administrator, but this might change in the future.
It also provides a convenient print view which allows people to print Tingo fields for playing.

## How to play

Print a grid of Tingo fields for a teacher. Each filed represents something (dumb?) they often do.
Once they do that, you mark that field using a pencil. If you have five marked fields in a vertical,
horizontal or diagonal row, you win. If you prefer, you can stand up and tell the rest of the class
by shouting "Bingo!". Then erase the marks you made and start over again.

Obviously, the game is most fun when played with friends. You can cooperate on creating the fields and
also play together. The fields are printed in random order to prevent everyone winning at the same time.

Tingo can obviously be used for things different than teachers, such as TV shows, politicians, university
professors, anything. Use your imagination.

## Installation

To install _Tingo_, you first need to build it: (assuming you're on GNU/Linux, other platforms work similarly)

````bash
git clone https://github.com/literalplus/tingo.git
cd sic
./gradlew build
cp application.yml-default application.yml
````

Then, you need to edit the `application.yml` config file with your favourite editor and insert database credentials.
_Tingo_ uses PostgreSQL 17.6. You do not need to perform any database setup except for creating
the database you named in your config file. (`tingo` by default)

You can then run the application either using Gradle directly:

````bash
./gradlew bootRun
````

or by running the `.jar` file created in the `build/libs/` directory.

It will start on port 8080 by default.

### Authentication settings

Authentication attempts to `/auth/login`, `/auth/register`, and `/auth/guest` share
a per-client limit of 20 requests per minute. Configure it with
`tingo.auth.rate-limit.requests`, `tingo.auth.rate-limit.window` (for example `1m`),
and `tingo.auth.rate-limit.max-clients` (default 10000). When the client table is
full, new clients are rejected until a slot expires. The limit is per application
instance; multiple replicas need a shared rate limiter to enforce a global limit.
The Micrometer counter `tingo.auth.rate_limit.rejected` records rejected requests;
expose it through your existing metrics setup if monitoring is desired.

By default, forwarded addresses are trusted from RFC 1918, loopback and link-local
IPv4 addresses, and IPv6 ULA addresses. These broad defaults let any directly
connected client in those ranges spoof `X-Forwarded-For`. Restrict
`tingo.auth.rate-limit.trusted-proxies` to the exact addresses or CIDR ranges of
the proxies whose connections reach the application, particularly when other
private-network clients can connect directly. The Helm value
`authRateLimit.trustedProxies` sets this property. Only trust proxies that sanitize
or append the actual client address to `X-Forwarded-For`; include all trusted hops
in the chain. Otherwise clients behind an untrusted proxy share a limit. Do not
enable container-level forwarded-header processing, which would replace the peer
address before it can be checked.

The authentication cookie is `Secure` by default. For local HTTP development only,
set `tingo.secure-auth-cookie: false` in your local configuration. Production should
use HTTPS and keep this setting enabled.

## Deployment

```bash
docker build -t registry.lit.plus/tingo:latest .
docker push registry.lit.plus/tingo:latest
helm install tingo charts/tingo --namespace=tingo-sic
```

## License

This project is licensed under the Apache License, Version 2.0. You can find a copy in the `LICENSE` file.

## Support

Please, just open an issue at [GitHub](https://github.com/xxyy/tingo/issues). Pull Requests are obviously welcome. 
