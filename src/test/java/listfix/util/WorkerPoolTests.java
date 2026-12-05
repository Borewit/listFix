package listfix.util;

import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class WorkerPoolTests
{
  @Test
  public void leavesOneProcessorToTheSystem()
  {
    assertEquals(1, WorkerPool.getParallelism(1), "Single processor");
    assertEquals(1, WorkerPool.getParallelism(2), "Two processors");
    assertEquals(7, WorkerPool.getParallelism(8), "Eight processors");
  }

  @Test
  public void runsParallelStreamOnWorkerThreads()
  {
    final Set<Thread> threads = ConcurrentHashMap.newKeySet();

    int sum = WorkerPool.invoke(() -> IntStream.rangeClosed(1, 10_000).parallel().map(i -> {
      threads.add(Thread.currentThread());
      return i;
    }).sum());

    assertEquals(50_005_000, sum, "Result of the task");
    assertTrue(threads.size() <= WorkerPool.getParallelism(),
      String.format("Used %d threads, with a parallelism of %d", threads.size(), WorkerPool.getParallelism()));
    for (Thread thread : threads)
    {
      assertTrue(thread.getName().startsWith(WorkerPool.THREAD_NAME_PREFIX), "Unexpected thread: " + thread.getName());
      assertTrue(thread.getPriority() < Thread.NORM_PRIORITY, "Worker threads run below normal priority");
    }
  }

  @Test
  public void propagatesExceptionOfTask()
  {
    assertThrows(IllegalStateException.class, () -> WorkerPool.invoke(() -> {
      throw new IllegalStateException("failed");
    }));
  }
}
