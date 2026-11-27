# BuggyWuggy 2.0

Release 2.0 is about work that is shared: time and money spent on it, queues of a team, issues
that only some people may see, tests, and processes in which several people work one after the
other. For the upgrade from 1.x, see the Installation Guide,
[From 1.x to 2.0](installation.md#from-1x-to-20).

## New

### Time tracking and budgets

Record the time you spent with a comment (*1h 30m*). The issue shows the total, also of its
sub-tasks. A project can have a budget in hours and money, cost rates per person, and *Required
time*: then every comment needs a time. Budgets and rates are only visible to *Budget managers*.
See [Time tracking](user-guide.md#time-tracking).

### Assigning to a group

An issue can wait in the queue of a group, such as *Support*, until a member takes it; it can
also be released back to the queue. Members see *Waiting in my groups* on *My issues* and get
the mails of the issue while it waits. The board has a lane per queue. See
[Assigning to a group](user-guide.md#assigning-to-a-group).

### Restricted issues

An issue can be visible only to its assignee, its group, chosen people and groups, and holders of
*View restricted issues*. For everyone else it does not exist: not in search, counts, the board,
links, mails or webhooks. See [Restricted issues](user-guide.md#restricted-issues).

### Tests

Test creators write test cases with steps per project, and copy them to other projects. A run is
an issue of type *Test* with its own copy of the steps, each passed, failed or not run. A run
that passes can resolve itself. Lists and the board show the progress; search filters on test
case and outcome. See [Tests](user-guide.md#tests).

### Processes

Process creators describe a process once: steps for a user, a group, the person who starts it or
someone chosen at the start, each waiting for other steps, with optional deadlines, test cases
and hidden steps. Starting it creates an issue of type *Process* with a sub-task per step. A step
becomes someone's turn, with a mail, when the steps it waits for are done. A rejected step, a
failed test or a passed deadline escalates to the person who started it, who can reopen,
reassign, skip, add steps or stop. The flow is shown as a tree. See
[Processes](user-guide.md#processes).

### Process export, import and templates

A process definition can be exported as a YAML file and imported again, into the same
definition, another project or another installation. The file has no record ids: steps have a
key, people and groups are named. An import is checked first and shows every problem with its
line, or which steps are added, removed and changed; missing people and groups can be turned into
*chosen at the start*. **From template…** offers a library of examples in English and Dutch,
right after installation, and the templates administrators add in **Administration → Process
templates**. See [Export and import](user-guide.md#export-and-import).

A step can also go to a **project role**, such as *Testers*: when the process starts, the step
goes to the role's member in that project, or the starter chooses among its members. One
definition or template thus works in every project. The shipped templates *Release*, *Change
request* and *Purchase request* use roles. See [Processes](user-guide.md#describing-a-process).

### Rights management

**Administration → Permission schemes** shows what each role may do as a table of permissions
against roles, with a tick box per cell. Schemes can be copied and chosen per project, and a
permission can also go to a group, a user, the project lead or anyone logged in.
**Administration → Project roles** adds, renames and deletes roles. In *Project settings →
People and roles* each role says what it may do, and **Check a person** shows why someone can
or cannot do something. Greyed-out buttons name the roles that would allow it. See
[Permission schemes](user-guide.md#permission-schemes).

### Backup and restore

**Administration → Backup** downloads a complete backup (database and attachments) as one zip,
made while BuggyWuggy keeps running, and restores such a zip: it is checked completely first,
and replaces all data in one step only when everything is in order. On the same server
second-factor login and webhooks keep working; backups of an older version are upgraded. See
[From the web interface](installation.md#from-the-web-interface).

### Smaller changes

- **Administration → Time tracking:** the currency and the length of a working day (for `4d`).
- **Administration → Resolutions:** choose which resolutions count as done for a process step.
- **New mails:** *Your turn*, *Process escalated* and *Process completed*, in English and Dutch,
  changeable on **Administration → E-mail**.
- **New webhook events:** `process.step_activated`, `process.escalated` and `process.completed`.
- **New project permissions:** *Budget manager*, *View restricted issues*, *Test creator* and
  *Process creator*, held by the project's *Administrators*, and by the new, empty roles
  *Budget managers*, *Auditors*, *Testers* and *Process owners*. In the default permission
  scheme *Budget managers*, *Testers* and *Process owners* may also be assigned issues and
  transition them, for the process steps given to their role.
- **New setting:** `buggywuggy.processes.deadline-interval` (default 60 seconds).
- **Faster deletes:** deleting a project with many issues, or an issue with many comments, no
  longer takes time that grows with the square of the number of comments (indexes added).
- **Reverse proxy templates:** `/api/v1/admin/restore` accepts uploads of any size and gets an
  hour; update your own proxy the same way to restore backups larger than 200 MB.

## Changed

- Issue lists, the board, *My issues* and group queues leave out process steps that wait for
  other steps. In the search, **More → Process step state** finds them.
- The issue types *Test* and *Process* come after *Feature* in every list of types.

## Upgrading

Make a backup, replace the jar and start it. The database is upgraded automatically; existing
issues stay as they were. Details: [From 1.x to 2.0](installation.md#from-1x-to-20).
