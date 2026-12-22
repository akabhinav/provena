# "make images" builds the app first. The standalone folder holds the server and only the packages that it uses.
FROM node:26-trixie-slim
ENV NODE_ENV=production HOSTNAME=0.0.0.0 PORT=3000
WORKDIR /app
COPY apps/studio-web/.next/standalone ./
USER node
CMD ["node", "server.js"]
