// jsdom does not implement scrolling; the router's scrollBehavior calls it on every navigation. The build tests run
// in Node, without window.
if (typeof window !== 'undefined') {
  window.scrollTo = () => {}
}
