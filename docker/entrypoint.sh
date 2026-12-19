#!/bin/sh
set -e

# Respect cloud host dynamic PORT (e.g. Render, Cloud Run, Railway), defaulting to 8080
PORT="${PORT:-8080}"
sed -i "s/port=\"8080\"/port=\"${PORT}\"/" /usr/local/tomcat/conf/server.xml

# Enable RemoteIpValve so Tomcat respects X-Forwarded-Proto (HTTPS) behind cloud load balancers
if ! grep -q "RemoteIpValve" /usr/local/tomcat/conf/server.xml; then
  sed -i 's|<Engine name="Catalina" defaultHost="localhost">|<Engine name="Catalina" defaultHost="localhost">\n      <Valve className="org.apache.catalina.valves.RemoteIpValve" protocolHeader="x-forwarded-proto" hostHeader="x-forwarded-host" />|' /usr/local/tomcat/conf/server.xml
fi

# Enforce SameSite=Lax on JSESSIONID cookies (CSRF defense while preserving Google OAuth redirects)
if ! grep -q "sameSiteCookies" /usr/local/tomcat/conf/context.xml; then
  sed -i 's|</Context>|    <CookieProcessor sameSiteCookies="Lax" />\n</Context>|' /usr/local/tomcat/conf/context.xml
fi

exec catalina.sh run
