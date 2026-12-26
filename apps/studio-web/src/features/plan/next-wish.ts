let waiting = "";

/** A wish that somebody typed on another page. It stays out of the address, so a link can never send one. */
export const nextWish = {
  leave: (wish: string) => {
    waiting = wish;
  },
  take: () => {
    const wish = waiting;
    waiting = "";
    return wish;
  },
};
