/** How the page was opened: `?embed=1` is the phone's own window; `devtools` and `swagperf` are iframes whose host
 *  shows the brand and the navigation, so both drop the sidebar and the title. */
export interface EmbedMode {
  embed: boolean;
  devtools: boolean;
}

export function parseEmbed(search: string): EmbedMode {
  const value = new URLSearchParams(search).get('embed');
  return { embed: value === '1', devtools: value === 'devtools' || value === 'swagperf' };
}
