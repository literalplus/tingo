# Kaniko replacement plan

## Status

Keep the Kaniko workflow until the `ci-runners` Kubernetes runner supports
Stacker's LXC build requirements. Stacker fails inside its job container with
`fork(): Operation not permitted`, including with `--privileged` and
`seccomp=unconfined`. This is a runner security/runtime limitation, not a
Stacker YAML or application build error.

## References

- Known Kaniko workflow baseline: commit `40952a9` (`Add reproducible build
  setup`).
- Stacker migration began at `5f109e6` (`Migrate container publishing to
  Stacker`).
- Latest Stacker attempt: commit `b302b2b` (`Allow Stacker LXC syscalls in job
  container`). The Stacker configuration and follow-up fixes remain in Git
  history for a future retry.

## Plan to replace Kaniko

1. Ask the runner administrator to provide a runner/container that permits
   Stacker's LXC process and namespace operations, with the required
   capabilities, seccomp policy, cgroup delegation, and overlay filesystem
   support. Alternatively, provision a dedicated Linux VM runner with those
   capabilities.
2. On that runner, validate `stacker check` and run
   `stacker build --layer-type tar --stacker-file stacker.yaml`. The target
   image is ARM64; use the matching pinned Stacker binary and checksum in the
   workflow.
3. Verify the built OCI image starts and the registry publish/tag behavior
   matches the existing pipeline.
4. Only after a successful runner build and publish, switch the workflow from
   Kaniko back to Stacker and update the build documentation.
