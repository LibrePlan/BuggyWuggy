# Checklist: assignee groups

Manual test of *Assigning to a group* in [plan-processes.md](../plan-processes.md) with
`scripts/try-branch.sh` (seed: `scripts/seed/assignee-groups.sh`). Passwords are in the output
of the script. Everything happens in project TRY.

## Setting the group (anna or admin)

- [ ] Open *Update the installation guide*. The right column has **Assignee group** with
      *No group*. Its list offers *Support* and *Second line*, not *Newsletter* (only jan, who
      may not be assigned).
- [ ] Choose *Support*: saved at once, and the **History** tab shows *Assignee group: Support*.
      Below the fields there is a **Take** button.
- [ ] **Create issue**: choose a group; a default assignee (yourself) is cleared, the field
      explains that the issue waits in the queue. After creating: no assignee, group set.

## Take and Release

- [ ] As **piet**: *Printer on the second floor is offline* shows **Take**. Take it: piet is the
      assignee, the group stays, the button becomes **Back to Support**. History: *Assignee
      → Piet Jansen*.
- [ ] **Back to Support**: no assignee again; the issue is in the queue.
- [ ] As **jan** (member, not assignable): **Take** is greyed out with a **?**; the tooltip says
      jan may not be assigned issues. The **?** opens the user guide at *Assigning to a group*.
- [ ] As **kees** (assignable, not in Support): Take greyed out, *Only members of Support…*.
- [ ] As **jan**, *VPN drops every hour* (taken by piet): no **Back to Support** that works
      (greyed out). As **anna** (may assign): **Back to Support** works.

## My issues, search and filters

- [ ] As **piet**, click **Issues** at the top: below the own issues is **Waiting in my
      groups** with the Support queue (not the taken issues).
- [ ] **Filters → Waiting in my groups** shows the same, with `group=mine&assignee=none` in
      the address. The Assignee column says *Queue Support*.
- [ ] **More → Assignee group**: *In my groups*, *No group*, *Support*. Filter on *Support*:
      the queued and the taken Support issues.

## Board

- [ ] Open the TRY board with swimlanes **Assignee**: lanes for the people, *Queue Support*
      and *Queue Second line* if something waits there, and *Unassigned*.
- [ ] Drag a card from *Unassigned* to *Queue Support*: it gets the group, without assignee.
- [ ] Drag a card from *Queue Support* to piet's lane: piet is the assignee, the group stays.
- [ ] Drag a card to *Unassigned*: assignee and group are both gone.

## Mail (mail catcher, if configured)

- [ ] Create an issue for *Support* as anna: piet and jan get a mail.
- [ ] piet takes it; anna comments: only piet gets a mail, jan does not.

## Group deleted, issue moved

- [ ] As admin, **Administration → Groups**: delete *Second line*. *Invoice PDF shows the wrong
      VAT rate* keeps anna as assignee, has no group, and the history says *Assignee group:
      Second line →* (empty).
- [ ] Create a project OTHER (without roles for piet). Move a Support issue there: the preview
      says the issue leaves the queue; afterwards it has no group.

## API and webhooks

- [ ] `GET /api/v1/issues/{key}` has `assigneeGroup` and `queue` (`canTake`, `takeBlocked`,
      `canRelease`).
- [ ] A webhook (Administration → Webhooks) posts `assigneeGroup` in the issue.
