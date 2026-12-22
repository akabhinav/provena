# "make images" builds the app first. The standalone folder holds the server and only the packages that it uses.
# This image holds Node and nothing else: no shell and no installer that somebody could misuse.
FROM gcr.io/distroless/nodejs26-debian13:nonroot@sha256:1999add58ac3e8267655ac284abb7a518edd4bc39c2d41fa77beb50844421661
ENV NODE_ENV=production HOSTNAME=0.0.0.0 PORT=3000
WORKDIR /app
COPY apps/studio-web/.next/standalone ./
CMD ["server.js"]
