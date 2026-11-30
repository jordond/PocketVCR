#!/usr/bin/env bash
# The lines of the visual comment that visual-comment.sh writes and visual-accept.sh matches.
# Source it. The `if` of visual-accept.yml's job matches the marker and the ticked box too: change
# it with these.

# Marks the comment as the visual one.
export VISUAL_MARKER='<!-- site-visual -->'
# Ends the line that holds the accept box, whatever state it is in.
export ACCEPT_MARKER='<!-- accept-baselines -->'
# The box, unticked.
export ACCEPT_BOX="- [ ] **Accept these screenshots as the new baselines** (commits them to this branch) $ACCEPT_MARKER"
