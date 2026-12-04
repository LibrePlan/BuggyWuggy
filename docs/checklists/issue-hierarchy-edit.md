# Checklist: changing an issue's type and parent

Manual test of [plan-issue-hierarchy-edit.md](../plan-issue-hierarchy-edit.md), on the try
server of `plan/issue-hierarchy-edit` (`scripts/try-branch.sh`, seed
`scripts/seed/issue-hierarchy-edit.sh`). Passwords: `buggywuggy-try` for the seeded users,
`admin` / `buggywuggy-admin`. The keys below are the seed's names; the try script prints the
real keys (*issues:* lines). Use a private window per user.

## A task into its epic (anna)

1. Log in as `anna` and open HE_LOGIN (*Fix the login page of the portal*). In the header,
   next to **Move**: **Type or parent**, with a circled **?**. In the side panel, next to
   *Task*, a small pencil.
2. Choose **Type or parent**. The dialog shows *Type: Task* and below it **Epic**, empty. Below
   that: *Nothing changes yet.*, and **Save** is disabled.
3. Click in **Epic** without typing: the list offers only the epics of TRY (*Customer
   portal*, *Mobile app*), no stories or tasks. Choose *Customer portal*. The line below says
   *Parent: none → HE_PORTAL*. Choose **Save**: a green note, the breadcrumb shows HE_PORTAL.
4. Open HE_PORTAL: HE_LOGIN is among *Issues in this epic*. The history of HE_LOGIN shows
   the parent change.
5. Back on HE_LOGIN, **Type or parent**, empty the **Epic** field, **Save**: the issue is at
   the top level again.

## A task into a sub-task, and back (anna)

6. Open HE_DOCS (*Write the export documentation*), **Type or parent**. Open the **Type**
   list: *Test* and *Process* are grey, each with the reason under it; *Epic*, *Story*,
   *Feature*, *Bug* and *Sub-task* can be chosen.
7. Choose *Sub-task*. The field below becomes **Parent issue**, empty, red: *A sub-task needs
   a parent issue.*; **Save** is disabled. Click in it: only stories, features, tasks and
   bugs of TRY are offered, not the epics and not HE_DOCS itself.
8. Choose HE_EXPORT. The line says *Type: Task → Sub-task · Parent: none → HE_EXPORT*.
   **Save**. HE_DOCS is a sub-task of HE_EXPORT; HE_EXPORT lists three sub-tasks.
9. On HE_DOCS, **Type or parent**, choose *Task*: the field becomes **Epic** and is empty (the
   story HE_EXPORT is no epic). **Save**: HE_DOCS is a task at the top level again.

## What cannot change (anna)

10. Open HE_EXPORT (a story with two sub-tasks), **Type or parent**: *Epic* and *Sub-task*
    are grey with *…has sub-tasks…* as reason; *Task* or *Bug* can be chosen.
11. Open HE_RUN (the test run): only *Test* can be chosen; the others are grey with the
    reason. HE_PROCESS: only *Process*.
12. Open HE_STEP (the step of HE_PROCESS): only *Sub-task*; the **Parent issue** field is
    disabled with a circled **?**: *A step of a process stays a sub-task of its process.*
13. Open the epic HE_PORTAL, **Type or parent**: the type list allows only *Epic* (it has
    issues), and below it: *An epic has no parent.*

## From the epic, and when creating (anna)

14. On HE_MOBILE choose **Add existing issue**. Click in **Issue**: stories, features, tasks
    and bugs of TRY. Type the key of HE_LOGIN: **Add**; HE_LOGIN is now in HE_MOBILE.
15. On HE_PORTAL, **Add existing issue**, choose HE_PUSH (in HE_MOBILE): an orange note says
    it moves from HE_MOBILE to HE_PORTAL. **Add**: HE_PUSH is in HE_PORTAL, no longer in
    HE_MOBILE. Choose HE_PUSH again: *…is already in…*, **Add** disabled.
16. On TRY, **Create issue**, type *Task*: an **Epic** field. Choose *Mobile app* and create:
    the new task is in HE_MOBILE. Choose type *Epic* or *Test*: the **Epic** field is gone.

## The board (anna)

17. Open the board of TRY. Each card has a small tree icon at the top right. Click it: the
    same dialog for that card; the card does not move or open. Dragging a card elsewhere
    still works.
18. Change a card's epic in the dialog with swimlanes *Epic*: the card moves to the new lane.

## Without Edit issues (jan)

19. Log in as `jan` (role *Users*, no *Edit issues*), open HE_LOGIN: **Type or parent** is
    there but disabled; its **?** says the permission *Edit issues* is needed. No pencil at
    *Type*. On HE_PORTAL **Add existing issue** is disabled. The board cards have no tree
    icon.
20. Switch the language to Nederlands: the dialog texts, the reasons and the permission note
    are Dutch.
